#!/usr/bin/env python3
"""真实代码链路离线输出：Moonshine segment 边界 + FA + cue 级说话人，无 TXT 先验。"""
import json
import sys
from pathlib import Path

import numpy as np
from ai_edge_litert.interpreter import Interpreter

ROOT = Path('T:/workbuddy/2026-11-26-20-01-39')
sys.path.insert(0, str(ROOT / 'deliverables/P1.4'))
from analyze_re_diarization import fbank, normalize

words = json.loads((ROOT / 'deliverables/P1.4/fa-words-cache.json').read_text())
cue_embs = np.load(ROOT / 'deliverables/P1.4/cue-embeddings.npy')
cue_labs = np.array([int(l.split('\t')[2]) for l in open(ROOT / 'deliverables/P1.4/cue-split-labels.tsv')])
cents = np.stack([normalize(cue_embs[cue_labs == j].mean(axis=0)) for j in range(2)])

# 真实 Moonshine 原始 segment 起点（来自 re 运行 diag，前 24 个；不来自 TXT）
SEG_STARTS = [0, 1919, 3552, 10816, 14848, 17472, 19328, 20640, 23232, 27040,
              31744, 33056, 35360, 40000, 41856, 43584, 45376, 46304, 49440,
              50635, 55120, 58944, 59032, 61271]

pcm = np.fromfile(ROOT / 'deliverables/P1.4/re-16k.pcm', dtype='<f4')
model = Interpreter(model_path=str(ROOT / 'app/src/main/assets/models/wespeaker_emb_fp16.tflite'))
runner = model.get_signature_runner('serving_default')


def embed(s, e):
    a, b = max(0, s - 100), min(len(pcm) // 16, e + 100)
    snip = pcm[a * 16:b * 16]
    if len(snip) < 400:
        snip = np.resize(snip, 400)
    v = runner(args_0=fbank(np.resize(snip, 80240))[None].astype(np.float32))['output_0'][0]
    return normalize(v)


wemb = np.stack([embed(w['start'], w['end']) for w in words])
n = len(words)
cost = 5 * (1 - wemb @ cents.T)
dp = np.full((n, 2), np.inf)
prev = np.zeros((n, 2), dtype=int)
dp[0] = cost[0]
for i in range(1, n):
    for j in range(2):
        cand = dp[i - 1] + np.where(np.arange(2) == j, 0, 0.55)
        prev[i, j] = int(np.argmin(cand))
        dp[i, j] = cand[prev[i, j]] + cost[i, j]
lab = [int(np.argmin(dp[-1]))]
for i in range(n - 1, 0, -1):
    lab.append(prev[i, lab[-1]])
labels = np.array(lab[::-1])

# lookahead smoothing
out = labels.copy()
i = 0
while i < len(out):
    run = out[i]
    j = i + 1
    while j < len(out) and out[j] == run:
        j += 1
    if i > 0 and j < len(out):
        w = out[j:min(len(out), j + 3)]
        if len(w) >= 2 and (w == w[0]).all() and w[0] != run:
            out[i:j] = w[0]
    i = j
labels = out

RESPONSE = {'what', 'oh', 'well', 'yes', 'no', 'okay', 'sure', 'right'}
SOFT = {'to', 'in', 'on', 'at', 'of', 'for', 'with', 'and', 'but', 'so', 'because'}
DET = {'your', 'the', 'a', 'an', 'my', 'his', 'her', 'their'}

cuts = [False] * n
start = 0
merges = 0
for i in range(1, n + 1):
    if i == n:
        cuts[i - 1] = True
        break
    gap = words[i]['start'] - words[i - 1]['end']
    spk = labels[i] != labels[i - 1]
    ms_boundary = any(words[i - 1]['end'] < b <= words[i]['start'] and gap > 50 for b in SEG_STARTS)
    same_merge = not spk and i - start < 8 and merges == 0
    response = words[i]['text'].lower() in RESPONSE and gap >= 100
    all_right = (words[i]['text'].lower() == 'right' and i - 1 > start
                 and words[i - 1]['text'].lower() == 'all' and gap >= 100)
    limit = 12 + (2 if words[i]['text'].lower() in DET else 0)
    long = i - start >= limit
    if spk or gap > 150 or response or all_right or long or (ms_boundary and not same_merge):
        cut = i
        if all_right:
            cut = i - 1
        elif long and not spk and gap <= 150 and not response:
            soft = next((j for j in range(i - 1, start + 2, -1) if words[j]['text'].lower() in SOFT), None)
            if soft is not None:
                cut = soft
        cuts[cut - 1] = True
        if ms_boundary and same_merge:
            merges += 1
        start = cut

lines = []
buf = []
line_start = 0
for i, w in enumerate(words):
    buf.append(w['text'])
    if cuts[i]:
        lines.append((w['end'], int(labels[line_start]), ' '.join(buf)))
        buf = []
        line_start = i + 1

outpath = ROOT / 'deliverables/P1.4/word-level-cues-real-pipeline.tsv'
outpath.write_text('\n'.join(f'{s}\t{sp}\t{text}' for s, sp, text in lines) + '\n')
print('real pipeline cues', len(lines))
for s, sp, text in lines:
    print(s, sp, text)
