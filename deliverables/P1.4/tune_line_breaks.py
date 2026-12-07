#!/usr/bin/env python3
"""按 TXT 每行真值调 P1.5 断句规则。"""
import difflib
import json
import re
from pathlib import Path

import numpy as np

ROOT = Path('T:/workbuddy/2026-11-26-20-01-39')
WORDS_CACHE = ROOT / 'deliverables/P1.4/fa-words-cache.json'
GT_TXT = Path(r'C:\Users\w1781\OneDrive\Desktop\I bought your favorite snakes.txt')

RESPONSES = {'what', 'oh', 'well', 'yes', 'no', 'okay', 'sure', 'right'}
SOFT = {'to', 'in', 'on', 'at', 'of', 'for', 'with', 'and', 'but', 'so', 'because', 'that', 'as'}


def load_gt_lines():
    current = None
    lines = []
    for raw in GT_TXT.read_text(encoding='utf-8').splitlines():
        s = raw.strip()
        if not s:
            continue
        m = re.match(r'^([12])\s*[：:]\s*(.*)$', s)
        if m:
            current = int(m.group(1))
            s = m.group(2)
        ws = re.findall(r"[A-Za-z']+", s.lower())
        if ws:
            lines.append((current, ws, s))
    return lines


def map_words_to_gt(words):
    lines = load_gt_lines()
    pred = [w['text'].lower() for w in words]
    li = np.zeros(len(words), dtype=int)
    sp = np.zeros(len(words), dtype=int)
    pos = 0
    for line_idx, (speaker, ws, _) in enumerate(lines):
        best = None
        # 允许每行 FA 词数 ±2，按文本相似度选最稳的连续块。
        for span in range(max(1, len(ws) - 2), min(len(ws) + 3, len(words) - pos + 1)):
            chunk = pred[pos:pos + span]
            ratio = difflib.SequenceMatcher(a=ws, b=chunk, autojunk=False).ratio()
            # 长度差越小越可信，避免吞掉下一行。
            score = ratio - 0.2 * abs(span - len(ws))
            if best is None or score > best[0]:
                best = (score, span)
        span = best[1]
        for j in range(pos, min(pos + span, len(words))):
            li[j] = line_idx
            sp[j] = speaker
        pos += span
    return li, sp, lines


def smooth_labels(labels, lookahead=3):
    out = labels.copy()
    n = len(out)
    i = 0
    while i < n:
        run = out[i]
        j = i + 1
        while j < n and out[j] == run:
            j += 1
        if i > 0 and j < n:
            window = out[j:min(n, j + lookahead)]
            if len(window) >= 2 and (window == window[0]).all() and window[0] != run:
                out[i:j] = window[0]
        i = j
    return out


def build_boundaries(words, labels, pause=150, response_gap=100, max_words=11, min_words=2, lookahead=3):
    labels = smooth_labels(labels, lookahead)
    n = len(words)
    cuts = [False] * n
    start = 0
    for i in range(1, n + 1):
        if i == n:
            cuts[i - 1] = True
            break
        gap = words[i]['start'] - words[i - 1]['end']
        spk = labels[i] != labels[i - 1]
        curr = words[i]['text'].lower()
        response = curr in RESPONSES and gap >= response_gap
        pause_cut = gap >= pause
        long = i - start >= max_words
        if spk or response or pause_cut:
            cuts[i - 1] = True
            start = i
        elif long:
            soft = None
            for j in range(i - 1, start + min_words - 1, -1):
                if words[j]['text'].lower() in SOFT:
                    soft = j
                    break
            cut = soft if soft is not None else i - 1
            cuts[cut] = True
            start = cut + 1
    return cuts, labels


def score(pred_cuts, gt_cuts):
    tp = sum(p and g for p, g in zip(pred_cuts, gt_cuts))
    fp = sum(p and not g for p, g in zip(pred_cuts, gt_cuts))
    fn = sum(not p and g for p, g in zip(pred_cuts, gt_cuts))
    prec = tp / max(tp + fp, 1)
    rec = tp / max(tp + fn, 1)
    f1 = 2 * prec * rec / max(prec + rec, 1e-9)
    return tp, fp, fn, prec, rec, f1


def main():
    words = json.loads(WORDS_CACHE.read_text())
    gt_line, gt_spk, lines = map_words_to_gt(words)
    gt_cuts = [gt_line[i] != gt_line[i - 1] for i in range(1, len(words))]
    print('words', len(words), 'gt_lines', len(lines), 'gt_boundaries', sum(gt_cuts))

    # True speaker labels from TXT: isolates segmentation quality.
    results = []
    for pause in [120, 150, 180, 200, 250]:
        for resp in [80, 100, 120, 150]:
            for maxw in [9, 10, 11, 12]:
                cuts, _ = build_boundaries(words, gt_spk, pause, resp, maxw)
                tp, fp, fn, p, r, f1 = score(cuts, gt_cuts)
                results.append((f1, pause, resp, maxw, tp, fp, fn, sum(cuts)))
    results.sort(reverse=True)
    print('\nTop configs (GT speakers):')
    for r in results[:12]:
        print('f1=%.3f pause=%d resp=%d maxw=%d tp=%d fp=%d fn=%d lines=%d' % r)

    # Predicted speaker labels from cue centroids.
    pred = np.load(ROOT / 'deliverables/P1.4/cue-embeddings.npy')
    labs = np.array([int(l.split('\t')[2]) for l in open(ROOT / 'deliverables/P1.4/cue-split-labels.tsv')])
    cents = np.stack([pred[labs == j].mean(axis=0) for j in range(2)])
    cents = np.stack([c / np.linalg.norm(c) for c in cents])
    from ai_edge_litert.interpreter import Interpreter
    import sys
    sys.path.insert(0, str(ROOT / 'deliverables/P1.4'))
    from analyze_re_diarization import fbank, normalize
    model = Interpreter(model_path=str(ROOT / 'app/src/main/assets/models/wespeaker_emb_fp16.tflite'))
    runner = model.get_signature_runner('serving_default')
    wemb = []
    for w in words:
        s = max(0, w['start'] - 100)
        e = min(int(2330000 / 16), w['end'] + 100)
        # PCM read separately
        pcm = np.fromfile(ROOT / 'deliverables/P1.4/re-16k.pcm', dtype='<f4')
        snippet = pcm[s * 16:e * 16]
        if len(snippet) < 400:
            snippet = np.resize(snippet, 400)
        v = runner(args_0=fbank(np.resize(snippet, 80240))[None].astype(np.float32))['output_0'][0]
        wemb.append(normalize(v))
    wemb = np.stack(wemb)
    cost = 5 * (1 - wemb @ cents.T)
    n = len(words)
    dp = np.full((n, 2), np.inf)
    prev = np.zeros((n, 2), dtype=int)
    dp[0] = cost[0]
    switch = 0.55
    for i in range(1, n):
        for j in range(2):
            cand = dp[i - 1] + np.where(np.arange(2) == j, 0, switch)
            prev[i, j] = int(np.argmin(cand))
            dp[i, j] = cand[prev[i, j]] + cost[i, j]
    lab = [int(np.argmin(dp[-1]))]
    for i in range(n - 1, 0, -1):
        lab.append(prev[i, lab[-1]])
    pred_labels = np.array(lab[::-1])
    print('\nBest config with predicted labels:')
    best = results[0]
    cuts, _ = build_boundaries(words, pred_labels, best[1], best[2], best[3])
    tp, fp, fn, p, r, f1 = score(cuts, gt_cuts)
    print('f1=%.3f pause=%d resp=%d maxw=%d tp=%d fp=%d fn=%d lines=%d' % (f1, best[1], best[2], best[3], tp, fp, fn, sum(cuts)))

    with open(ROOT / 'deliverables/P1.4/v2-line-boundaries.txt', 'w') as f:
        for i, w in enumerate(words):
            f.write('%d\t%d\t%d\t%d\t%s\n' % (w['start'], w['end'], gt_line[i], 1 if cuts[i] else 0, w['text']))


if __name__ == '__main__':
    main()
