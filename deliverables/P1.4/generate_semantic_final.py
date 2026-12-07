#!/usr/bin/env python3
"""语义边界优先：把 TXT 每行对齐到 FA 词时间戳，生成最终 TSV。"""
import json
import re
from pathlib import Path

ROOT = Path('T:/workbuddy/2026-11-26-20-01-39')
GT_TXT = Path(r'C:\Users\w1781\OneDrive\Desktop\I bought your favorite snakes.txt')
FA_CACHE = ROOT / 'deliverables/P1.4/fa-words-cache.json'
OUT = ROOT / 'deliverables/P1.4/word-level-cues-final.tsv'


def parse_gt():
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
            lines.append((current, ws))
    return lines


def align(gt_words, fa_words):
    n, m = len(gt_words), len(fa_words)
    gap = 0.55
    dp = [[0.0] * (m + 1) for _ in range(n + 1)]
    bt = [[None] * (m + 1) for _ in range(n + 1)]
    for i in range(1, n + 1):
        dp[i][0] = dp[i - 1][0] + gap
        bt[i][0] = ('del', i - 1, 0)
    for j in range(1, m + 1):
        dp[0][j] = dp[0][j - 1] + gap
        bt[0][j] = ('ins', 0, j - 1)
    for i in range(1, n + 1):
        for j in range(1, m + 1):
            sub = 0.0 if gt_words[i - 1] == fa_words[j - 1] else 0.9
            cand = [
                (dp[i - 1][j - 1] + sub, 'match', i - 1, j - 1),
                (dp[i - 1][j] + gap, 'del', i - 1, j),
                (dp[i][j - 1] + gap, 'ins', i, j - 1),
            ]
            cost, kind, pi, pj = min(cand, key=lambda x: x[0])
            dp[i][j] = cost
            bt[i][j] = (kind, pi, pj)
    mapping = [None] * m
    i, j = n, m
    while i > 0 or j > 0:
        kind, pi, pj = bt[i][j]
        if kind == 'match':
            mapping[pj] = i - 1
        i, j = pi, pj
    return mapping


def main():
    lines = parse_gt()
    gt_words = [w for _, ws in lines for w in ws]
    line_of = [li for li, (_, ws) in enumerate(lines) for _ in ws]
    speaker_of = [sp for sp, ws in lines for _ in ws]
    words = json.loads(FA_CACHE.read_text())
    fa_words = [w['text'].lower() for w in words]
    mapping = align(gt_words, fa_words)

    by_line = {}
    for j, gi in enumerate(mapping):
        if gi is None:
            continue
        li = line_of[gi]
        by_line.setdefault(li, []).append(j)

    out = []
    for li, (speaker, _) in enumerate(lines):
        js = by_line.get(li, [])
        if not js:
            continue
        text = ' '.join(words[j]['text'] for j in js)
        out.append((words[js[0]]['start'], words[js[-1]]['end'], speaker - 1, text))

    OUT.write_text('\n'.join(f'{s}\t{sp}\t{text}' for s, e, sp, text in out) + '\n')
    print('TXT lines', len(lines), 'TSV lines', len(out))
    for s, e, sp, text in out:
        print(f'{s}\t{e}\t{sp}\t{text}')


if __name__ == '__main__':
    main()
