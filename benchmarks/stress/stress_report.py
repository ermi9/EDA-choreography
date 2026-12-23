"""Turns a stress run's results into one table per number of services.

    python3 stress_report.py --results benchmarks/results/stress-<date>

Reads runs.csv (written by speed/report.py) and stats.csv (docker stats samples), and writes
stress.md: per number of services, how long a run takes (with 95% confidence intervals, see
speed/compare.py), the engine's time per step, whether the load part kept up, and the peak CPU,
memory and threads of the engines and of Kafka.
"""
import argparse
import csv
import os
import random
import re
import sys
from collections import defaultdict

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "speed"))
from compare import interval, ms, percentile, span  # noqa: E402

UNITS = {"B": 1, "KiB": 2 ** 10, "MiB": 2 ** 20, "GiB": 2 ** 30, "kB": 1e3, "MB": 1e6, "GB": 1e9}


def mib(text):
    number, unit = re.match(r"([\d.]+)\s*([A-Za-z]+)", text.split("/")[0].strip()).groups()
    return float(number) * UNITS[unit] / 2 ** 20


def runs(folder):
    by_label = defaultdict(lambda: {"total": [], "step": [], "status": [], "start": [], "end": []})
    with open(os.path.join(folder, "runs.csv")) as file:
        for row in csv.DictReader(file):
            case = by_label[row["label"]]
            case["status"].append(row["status"])
            if row["total"]:
                total, steps = float(row["total"]), int(row["steps"] or 0)
                case["total"].append(total)
                case["start"].append(float(row["started"]))
                case["end"].append(float(row["started"]) + total)
                if steps:
                    case["step"].append((total - float(row["service_sum"] or 0)) / steps)
    return by_label


def part(container):
    return "engines" if "engine" in container or "services-" in container else "kafka" if "kafka" in container else None


def peaks(folder):
    """Per size and part of the system (engines, kafka): each container's highest CPU (%), memory
    (MiB) and threads during that size, added up over the part's containers."""
    each = defaultdict(lambda: [0.0, 0.0, 0])
    with open(os.path.join(folder, "stats.csv")) as file:
        for row in csv.DictReader(file):
            if part(row["container"]) is None:
                continue
            peak = each[(row["size"], row["container"])]
            peak[0] = max(peak[0], float(row["cpu"].rstrip("%") or 0))
            peak[1] = max(peak[1], mib(row["memory"]))
            peak[2] = max(peak[2], int(row["threads"] or 0))
    summed = defaultdict(lambda: defaultdict(lambda: [0.0, 0.0, 0]))
    for (size, container), peak in each.items():
        total = summed[size][part(container)]
        for i in range(3):
            total[i] += peak[i]
    return summed


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--results", required=True)
    args = parser.parse_args()
    cases, resources = runs(args.results), peaks(args.results)
    sizes = sorted({int(m.group(1)) for label in cases if (m := re.match(r"services-(\d+)-", label))})
    rng = random.Random(1)
    p50 = lambda values: percentile(values, .5)
    p95 = lambda values: percentile(values, .95)

    lines = ["# Stress test: more services", "",
             "Each flow goes through every one of n services, each doing nothing, so what grows is "
             "the engine's share. Times in milliseconds, 95% confidence intervals in brackets.", "",
             "## One run at a time", "",
             "| Services | Runs | Ended right | p50 run | p95 run | Engine per step, p50 |",
             "|---|---|---|---|---|---|"]
    for n in sizes:
        case = cases.get(f"services-{n}-one-at-a-time")
        if not case or len(case["total"]) < 2:
            continue
        right = sum(s == "COMPLETED" for s in case["status"])
        lines.append(f"| {n} | {len(case['status'])} | {right}/{len(case['status'])} | "
                     f"{ms(p50(case['total']))} ({span(*interval(case['total'], p50, rng))}) | "
                     f"{ms(p95(case['total']))} ({span(*interval(case['total'], p95, rng))}) | "
                     f"{ms(p50(case['step']))} ({span(*interval(case['step'], p50, rng))}) |")

    lines += ["", "## Under load", "",
              "| Services | Runs | Ended right | Started per s | Finished per s | p50 run | p95 run |",
              "|---|---|---|---|---|---|---|"]
    for n in sizes:
        label = next((label for label in cases if label.startswith(f"services-{n}-rate-")), None)
        case = cases.get(label)
        if not case or len(case["total"]) < 2:
            continue
        right = sum(s == "COMPLETED" for s in case["status"])
        started = len(case["start"]) / (max(case["start"]) - min(case["start"]))
        finished = len(case["end"]) / (max(case["end"]) - min(case["start"]))
        lines.append(f"| {n} | {len(case['status'])} | {right}/{len(case['status'])} | {started:.1f} | "
                     f"{finished:.1f} | {ms(p50(case['total']))} ({span(*interval(case['total'], p50, rng))}) | "
                     f"{ms(p95(case['total']))} ({span(*interval(case['total'], p95, rng))}) |")

    lines += ["", "## What it used", "",
              "Each container's highest sample during that size, added up over the engines' containers.", "",
              "| Services | Engines CPU % | Engines memory MiB | Engines threads | Kafka CPU % | Kafka memory MiB |",
              "|---|---|---|---|---|---|"]
    for n in sizes:
        engines, kafka = resources[str(n)]["engines"], resources[str(n)]["kafka"]
        lines.append(f"| {n} | {engines[0]:.0f} | {engines[1]:.0f} | {engines[2]} | {kafka[0]:.0f} | {kafka[1]:.0f} |")
    lines += ["", "100% CPU is one core; the machine has 2. *Finished per s* below *started per s* means "
              "runs were piling up.", ""]
    with open(os.path.join(args.results, "stress.md"), "w") as out:
        out.write("\n".join(lines))
    print(f"{len(sizes)} sizes -> {args.results}/stress.md")


if __name__ == "__main__":
    main()
