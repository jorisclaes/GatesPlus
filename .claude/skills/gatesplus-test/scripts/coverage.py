#!/usr/bin/env python3
"""Line coverage per class from build/reports/jacoco/coverage, least covered first.

Usage: coverage.py            all classes with uncovered lines
       coverage.py GateService SessionManager   also the uncovered line numbers of these classes
"""
import csv
import pathlib
import re
import sys

root = pathlib.Path(__file__).resolve().parents[4] / "build/reports/jacoco/coverage"
rows = {}
for r in csv.DictReader(open(root / "coverage.csv")):
    c = rows.setdefault((r["PACKAGE"], r["CLASS"].split(".")[0]), [0, 0])
    c[0] += int(r["LINE_MISSED"])
    c[1] += int(r["LINE_COVERED"])
missed, covered = (sum(c[i] for c in rows.values()) for i in (0, 1))
print(f"total {100 * covered / (missed + covered):.0f}%")
for (package, name), (m, k) in sorted(rows.items(), key=lambda e: -e[1][0]):
    wanted = name in sys.argv[1:]
    if not wanted and (m == 0 or len(sys.argv) > 1):
        continue
    print(f"{name:28} {100 * k / (m + k):3.0f}%  {m} lines missed")
    if wanted:
        page = (root / "html" / package / f"{name}.java.html").read_text()
        print("  not covered:", " ".join(re.findall(r'class="nc[^"]*" id="L(\d+)"', page)))
