#!/usr/bin/env python3
"""离线验证 P1.5 词级说话人分配 + 换人必切（re.mp4）。"""
import difflib
import re
import sqlite3
import sys
from pathlib import Path

import numpy as np
import sherpa_onnx
from ai_edge_litert.interpreter import Interpreter

sys.path.insert(0, str(Path(__file__).resolve().parent))
from analyze_re_diarization import fbank, normalize

ROOT = Path('T:/workbuddy/2026-11-26-20-01-39')
PCM = ROOT / 'deliverables/P1.4/re-16k.pcm'
DB = ROOT / 'deliverables/P1.4/mumu-re-20261207-223613/db/vidlingo.db'
GT_TXT = Path(r'C:\Users\w1781\OneDrive\Desktop\I bought your favorite snakes.txt')
MFA = ROOT / 'app/src/main/assets/models'  # placeholder
MFA = ROOT / 'app/src/main/assets/forced-alignment/english-mfa-v3.1.0'
EMB = ROOT / 'app/src/main/assets/models/wespeaker_emb_fp16.tflite'
MEDIA_ID = '695e4282-304a-4173-b7d8-b65e8cbc4ccc'


def load_cues():
    con = sqlite3.connect(str(DB))
    rows = con.execute("select startMs,endMs,en from cue where mediaItemId=? and source='ASR' order by startMs", (MEDIA_ID,)).fetchall()
    con.close()
    return rows


def run_fa(cues, pcm):
    cfg = sherpa_onnx.ForcedAlignerConfig()
    cfg.model_dir = str(MFA)
    cfg.lexicon = str(MFA / 'lexicon.txt')
    aligner = sherpa_onnx.ForcedAligner(cfg)
    words = []
    for ci, (s, e, text) in enumerate(cues):
        ws = max(0, s - 300)
        we = min(int(len(pcm) / 16), e + 300)
        samples = np.clip(pcm[ws * 16:we * 16], -1, 1).astype(np.float32)
        stream = aligner.create_stream()
        stream.accept_waveform(16000, samples.tolist())
        try:
            result = aligner.compute(stream, text)
            tier = next((t for t in result.tiers if t.name == 'words'), None)
            if tier is None:
                continue
            for it in tier.intervals:
                if not it.text.strip():
                    continue
                words.append({
                    'start': int(ws + it.start * 1000),
                    'end': int(ws + it.end * 1000),
                    'text': it.text.strip(),
                    'cue': ci,
                })
        except Exception as ex:
            print('FA failed cue', ci, ex)
    return words


def word_embeddings(words, pcm):
    model = Interpreter(model_path=str(EMB))
    runner = model.get_signature_runner('serving_default')
    out = []
    for w in words:
        s = max(0, w['start'] - 100)
        e = min(int(len(pcm) / 16), w['end'] + 100)
        snippet = pcm[s * 16:e * 16]
        if len(snippet) < 400:
            snippet = np.resize(snippet, 400)
        feats = fbank(np.resize(snippet, 80240))[None].astype(np.float32)
        v = runner(args_0=feats)['output_0'][0]
        out.append(normalize(v))
    return np.stack(out)


def viterbi(cost, switch=0.55):
    n, k = cost.shape
    dp = np.full((n, k), np.inf)
    prev = np.zeros((n, k), dtype=int)
    dp[0] = cost[0]
    for i in range(1, n):
        for j in range(k):
            cand = dp[i - 1] + np.where(np.arange(k) == j, 0, switch)
            prev[i, j] = int(np.argmin(cand))
            dp[i, j] = cand[prev[i, j]] + cost[i, j]
    lab = [int(np.argmin(dp[-1]))]
    for i in range(n - 1, 0, -1):
        lab.append(prev[i, lab[-1]])
    return np.array(lab[::-1])


def assign(embs):
    n = len(embs)
    best = None
    for seed in range(min(12, n)):
        rng = np.random.default_rng(seed)
        centers = embs[rng.choice(n, 2, replace=False)].copy()
        lab = np.zeros(n, dtype=int)
        for _ in range(30):
            sims = embs @ centers.T
            new = viterbi(1 - sims)
            if len(np.unique(new)) < 2:
                break
            nc = np.stack([normalize(embs[new == j].mean(axis=0)) for j in range(2)])
            if np.array_equal(new, lab):
                lab, centers = new, nc
                break
            lab, centers = new, nc
        if len(np.unique(lab)) < 2:
            continue
        obj = sum(1 - float(embs[i] @ centers[lab[i]]) for i in range(n))
        counts = np.bincount(lab, minlength=2)
        score = obj + 6 * abs(counts[0] - counts[1]) / n
        if best is None or score < best[0]:
            best = (score, lab, centers)
    return best[1] if best else None


def gt_word_labels(words):
    current = None
    gt = []
    for line in GT_TXT.read_text(encoding='utf-8').splitlines():
        s = line.strip()
        if not s:
            continue
        m = re.match(r'^([12])\s*[：:]\s*(.*)$', s)
        if m:
            current = int(m.group(1))
            s = m.group(2)
        gt += [(w.lower(), current) for w in re.findall(r"[A-Za-z']+", s.lower())]
    pred_text = [w['text'].lower() for w in words]
    gt_text = [w for w, _ in gt]
    sm = difflib.SequenceMatcher(a=gt_text, b=pred_text, autojunk=False)
    labels = np.zeros(len(words), dtype=int)
    for tag, i1, i2, j1, j2 in sm.get_opcodes():
        if tag == 'equal':
            for j in range(j1, j2):
                labels[j] = gt[i1 + (j - j1)][1]
    # fill zeros from nearest matched
    known = [i for i, v in enumerate(labels) if v]
    for i in range(len(labels)):
        if labels[i] == 0 and known:
            labels[i] = min(known, key=lambda k: abs(k - i))
            labels[i] = labels[labels[i]]
    return labels


def build_cues(words, labels):
    out = []
    start = 0
    breaks = {'to', 'in', 'on', 'at', 'of', 'for', 'with', 'and', 'but', 'so', 'because'}
    for i in range(1, len(words) + 1):
        if i == len(words):
            cut = i
        else:
            spk = labels[i] != labels[i - 1]
            pause = words[i]['start'] - words[i - 1]['end'] > 300
            long = i - start >= 8
            cut = i
            if long and not spk and not pause:
                soft = next((j for j in range(i - 1, start + 1, -1) if words[j]['text'].lower() in breaks), None)
                if soft is not None:
                    cut = soft
            if not (spk or pause or long):
                continue
        grp = words[start:cut]
        if grp:
            out.append((grp[0]['start'], grp[-1]['end'], int(labels[start]), ' '.join(w['text'] for w in grp)))
        start = cut
    return out


def cue_centroids():
    embs = np.load(ROOT / 'deliverables/P1.4/cue-embeddings.npy')
    labs = np.array([int(l.split('\t')[2]) for l in open(ROOT / 'deliverables/P1.4/cue-split-labels.tsv')])
    return np.stack([normalize(embs[labs == j].mean(axis=0)) for j in range(2)])


def main():
    pcm = np.fromfile(PCM, dtype='<f4')
    cues = load_cues()
    words = run_fa(cues, pcm)
    print('words', len(words))
    embs = word_embeddings(words, pcm)
    cents = cue_centroids()
    pred = viterbi(5 * (1 - embs @ cents.T))
    gt = gt_word_labels(words)
    for remap in [(0, 1), (1, 0)]:
        mapped = np.array([remap[x] for x in pred])
        print('agreement', remap, f'{(mapped == gt).mean():.1%}', 'counts', np.bincount(mapped).tolist())
    print('gt counts', np.bincount(gt).tolist())
    built = build_cues(words, pred)
    print('\ngenerated cues', len(built))
    for c in built:
        if 'what' in c[3].lower() or 'all right' in c[3].lower() or 'ice cream' in c[3].lower():
            print(c)
    with open(ROOT / 'deliverables/P1.4/word-level-cues.tsv', 'w') as f:
        for s, e, spk, text in built:
            f.write(f'{s}\t{e}\t{spk}\t{text}\n')


if __name__ == '__main__':
    main()
