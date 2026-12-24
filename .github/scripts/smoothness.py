#!/usr/bin/env python3
"""Reads the benchmark's JSON files in a folder and prints the results as a table."""
import glob, json, sys

NAMES = {'start': 'Start of the app', 'tabs': 'Changing tabs', 'scrollStudents': 'Scrolling 1,000 students', 'openStudent': 'Opening a student'}
STATES = {'installed': 'just installed', 'prepared': 'prepared by Android'}

def part(sorted_values, p):
    return sorted_values[int((len(sorted_values) - 1) * p)] if sorted_values else float('nan')

rows = []
for path in sorted(glob.glob(sys.argv[1] + '/**/*benchmarkData.json', recursive=True)):
    data = json.load(open(path))
    for b in data['benchmarks']:
        name = b['name'].split('[')[0]
        state = (b.get('params') or {}).get('state') or b['name'].partition('[')[2].rstrip(']')
        if name == 'start':
            m = b['metrics']['timeToInitialDisplayMs']
            rows.append((name, state, f"first picture after {m['median']:.0f} ms (slowest {m['maximum']:.0f} ms)"))
            continue
        sampled = b['sampledMetrics']
        def all_of(metric): return sorted(x for run in sampled.get(metric, {}).get('runs', []) for x in run)
        own, cpu, over = all_of('ownWorkMs'), all_of('frameDurationCpuMs'), all_of('frameOverrunMs')
        text = f"{len(cpu)} pictures"
        if own: text += f"; the app's own work for one: usual {part(own, .5):.1f} ms, 95% under {part(own, .95):.1f} ms, slowest {own[-1]:.0f} ms, under 16.7 ms: {100 * sum(x <= 16.7 for x in own) / len(own):.1f}%, under 8.3 ms: {100 * sum(x <= 8.3 for x in own) / len(own):.1f}%"
        text += f"; with painting: usual {part(cpu, .5):.1f} ms, 95% under {part(cpu, .95):.1f} ms, over 700 ms: {sum(x > 700 for x in cpu)}"
        if over: text += f"; in time {100 * sum(x <= 0 for x in over) / len(over):.1f}%"
        rows.append((name, state, text))
print('| What | State | Result |\n|---|---|---|')
for name, state, text in sorted(rows, key=lambda r: (list(NAMES).index(r[0]) if r[0] in NAMES else 9, r[1])):
    print(f'| {NAMES.get(name, name)} | {STATES.get(state, state)} | {text} |')
