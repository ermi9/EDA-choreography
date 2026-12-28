"""Sums up several rounds of the speed test, one line per case and system.

    python3 rounds.py --results results --out rounds.md engine temporal

For each system it reads results/<system>-1, -2 and so on, each what speed.sh wrote for one round.
A round starts every system from nothing, so rounds differ as two days would, and runs in one round
do not. That is why the spread shown is over the rounds' medians, not over single runs.
"""
import argparse
import csv
import glob
import os
import statistics
from collections import defaultdict


def percentile(values, share):
    ordered = sorted(values)
    return ordered[min(len(ordered) - 1, max(0, round(share * len(ordered) + 0.5) - 1))]


def read(folder):
    """Per case: each run's time in seconds, how many ended wrong, and runs finished per second."""
    cases = defaultdict(lambda: {"total": [], "wrong": 0, "start": [], "end": []})
    with open(os.path.join(folder, "runs.csv")) as file:
        for row in csv.DictReader(file):
            case = cases[row["label"]]
            wanted = "COMPENSATED" if "failing" in row["label"] else "COMPLETED"
            case["wrong"] += row["status"] != wanted
            if row["total"]:
                start, total = float(row["started"]), float(row["total"])
                case["total"].append(total)
                case["start"].append(start)
                case["end"].append(start + total)
    return cases


def summary(values, digits=0):
    """The middle round, then the lowest and highest."""
    return f"{statistics.median(values):.{digits}f} ({min(values):.{digits}f}–{max(values):.{digits}f})"


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("systems", nargs="+")
    parser.add_argument("--results", required=True)
    parser.add_argument("--out", required=True)
    args = parser.parse_args()

    rounds = {}
    for system in args.systems:
        folders = sorted(glob.glob(os.path.join(args.results, f"{system}-[0-9]*")))
        rounds[system] = [read(folder) for folder in folders]
    names = sorted({name for found in rounds.values() for one in found for name in one})

    tables = [
        ("Typical run (p50), ms", lambda case: percentile(case["total"], .5) * 1000, 0),
        ("Slowest 5% (p95), ms", lambda case: percentile(case["total"], .95) * 1000, 0),
        ("Runs finished per second", lambda case: len(case["end"]) / (max(case["end"]) - min(case["start"])), 1),
    ]
    lines = ["The middle round, with the lowest and highest round in brackets.", ""]
    for title, measure, digits in tables:
        lines += [f"## {title}", "", "| Case | " + " | ".join(args.systems) + " |", "|---|" + "---|" * len(args.systems)]
        for name in names:
            cells = []
            for system in args.systems:
                values = [measure(one[name]) for one in rounds[system] if one[name]["total"]]
                cells.append(summary(values, digits) if values else "")
            lines.append(f"| {name} | " + " | ".join(cells) + " |")
        lines.append("")
    for system in args.systems:
        runs = sum(len(case["total"]) for one in rounds[system] for case in one.values())
        wrong = sum(case["wrong"] for one in rounds[system] for case in one.values())
        lines.append(f"- {system}: {len(rounds[system])} rounds, {runs} runs, {wrong} ended wrong")
    with open(args.out, "w") as out:
        out.write("\n".join(lines) + "\n")
    print(f"{len(names)} cases -> {args.out}")


if __name__ == "__main__":
    main()
