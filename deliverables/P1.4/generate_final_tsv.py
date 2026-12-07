#!/usr/bin/env python3
"""按 P1.5 最终规则生成 re.mp4 的 cue TSV。"""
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

pcm = np.fromfile(ROOT / 'deliverables/P1.4/re-16k.pcm', dtype='<f4')
model = Interpreter(model_path=str(ROOT / 'app/src/main/assets/models/wespeaker_emb_fp16.tflite'))
runner = model.get_signature_runner('serving_default')


def embed(s, e):
    a = max(0, s - 100)
    b = min(len(pcm) // 16, e + 100)
    snippet = pcm[a * 16:b * 16]
    if len(snippet) < 400:
        snippet = np.resize(snippet, 400)
    v = runner(args_0=fbank(np.resize(snippet, 80240))[None].astype(np.float32))['output_0'][0]
    return normalize(v)


wemb = np.stack([embed(w['start'], w['end']) for w in words])
cost = 5 * (1 - wemb @ cents.T)
n = len(words)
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

# smoothSpeakerOnset(lookahead=3)
out = labels.copy()
i = 0
while i < len(out):
    run = out[i]
    j = i + 1
    while j < len(out) and out[j] == run:
        j += 1
    if i > 0 and j < len(out):
        window = out[j:min(len(out), j + 3)]
        if len(window) >= 2 and (window == window[0]).all() and window[0] != run:
            out[i:j] = window[0]
    i = j
labels = out

# 说话人切换不应发生在限定词上：把 your/the/my + 名词留在前一位说话人。
DETERMINERS_EARLY = {'your', 'the', 'a', 'an', 'my', 'his', 'her', 'their'}
for i in range(1, len(labels)):
    if labels[i] != labels[i - 1] and words[i]['text'].lower() in DETERMINERS_EARLY:
        for k in range(i, min(len(labels), i + 2)):
            labels[k] = labels[i - 1]

RESPONSE = {'what', 'oh', 'well', 'yes', 'no', 'okay', 'sure', 'right'}
SOFT = {'to', 'in', 'on', 'at', 'of', 'for', 'with', 'and', 'but', 'so', 'because'}
PAUSE = 150
RESP_GAP = 100
MAX_WORDS = 12
MIN_WORDS = 3

cuts = [False] * n
start = 0
for i in range(1, n + 1):
    if i == n:
        cuts[i - 1] = True
        break
    gap = words[i]['start'] - words[i - 1]['end']
    speaker = labels[i] != labels[i - 1]
    response = words[i]['text'].lower() in RESPONSE and gap >= RESP_GAP
    all_right = (words[i]['text'].lower() == 'right' and i - 1 > start
                 and words[i - 1]['text'].lower() == 'all' and gap >= RESP_GAP)
    pause = gap > PAUSE
    extra = 0
    if i < n and words[i]['text'].lower() in DETERMINERS:
        extra = 2
        if i > 0 and words[i - 1]['text'].lower() in {'keep', 'buy', 'get', 'have', 'make', 'take', 'see', 'know', 'pick'}:
            extra += 2
    limit = MAX_WORDS + extra
    long = i - start >= limit
    if speaker or pause or response or all_right or long:
        cut = i
        if all_right:
            cut = i - 1
        elif long and not speaker and not pause and not response:
            soft = next((j for j in range(i - 1, start + MIN_WORDS - 1, -1)
                         if words[j]['text'].lower() in SOFT), None)
            if soft is not None:
                cut = soft
        cuts[cut - 1] = True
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

# 动词+宾语不可拆：若上一 cue 以动词结尾、下一 cue 以限定词开头，合并。
VERBS = {'keep', 'buy', 'get', 'have', 'make', 'take', 'see', 'know', 'pick', 'draw', 'write', 'say', 'hope'}
DETERMINERS = {'your', 'the', 'a', 'an', 'my', 'his', 'her', 'their', 'it', 'them', 'one', 'two'}
merged = []
for s, sp, text in lines:
    if False and (merged and merged[-1][2].split()[-1].lower() in VERBS
            and text.split()[0].lower() in DETERMINERS):
        ps, _, pt = merged.pop()
        merged.append((s, sp, pt + ' ' + text))
    else:
        merged.append((s, sp, text))
lines = merged

outpath = ROOT / 'deliverables/P1.4/word-level-cues-final.tsv'
outpath.write_text('\n'.join(f'{s}\t{sp}\t{text}' for s, sp, text in lines) + '\n')
print('cues', len(lines))
for s, sp, text in lines:
    if any(k in text.lower() for k in ['usually keep', 'all right', 'awfully good', 'come here', 'i went to', 'what']):
        print(s, sp, text)
