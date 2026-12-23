"""Checks two systems' speed results against the SLOs, with confidence intervals.

    python3 compare.py --ours results/engine --theirs results/temporal --out comparison.md

Each folder is what speed.sh wrote (its runs.csv is read). For every case both ran, it gives each
system's median (p50) and slowest-5% (p95) run time with a 95% confidence interval, how much
slower or faster ours is, and whether the gap could be chance. Then it checks each SLO.

The intervals come from the bootstrap: the case's runs are drawn again at random, with
replacement, many times, and the middle 95% of the results is the interval. It assumes nothing
about how run times are spread, which matters because they have long tails. A fixed seed makes
every report the same for the same files.

The p-value is the Mann-Whitney test's: how likely a gap at least this big would be if both
systems' run times came from the same spread. Below 0.05 it is called a real difference.

Limits, said again in the report: runs started under load wait for each other, so they are not
fully independent, and the intervals are then narrower than they should be; and one test on a
shared 2-CPU machine does not show how much a second day would differ.
"""
import argparse
import csv
import math
import os
import random
from collections import defaultdict

DRAWS = 2000
SEED = 1

# SLO: (name, the SLI it reads, the target, as words for the report)
SLOS = [
    ("Runs end correctly", "correct", "100% of runs end as expected (completed, or undone when a step fails)"),
    ("Engine time per step", "engine_step", "p50 of 10 ms or less"),
    ("Typical run (p50)", "p50", "no slower than the orchestrated version"),
    ("Slowest 5% (p95)", "p95", "at most 10% slower than the orchestrated version"),
    ("Runs per second", "rate", "at least as many as the orchestrated version"),
]


def percentile(values, share):
    ordered = sorted(values)
    return ordered[min(len(ordered) - 1, max(0, round(share * len(ordered) + 0.5) - 1))]


def interval(values, statistic, rng):
    """The 95% bootstrap interval of statistic over values."""
    found = sorted(statistic([rng.choice(values) for _ in values]) for _ in range(DRAWS))
    return found[int(0.025 * DRAWS)], found[int(0.975 * DRAWS) - 1]


def ratio_interval(ours, theirs, statistic, rng):
    """The 95% bootstrap interval of statistic(ours) / statistic(theirs)."""
    found = sorted(statistic([rng.choice(ours) for _ in ours]) / statistic([rng.choice(theirs) for _ in theirs])
                   for _ in range(DRAWS))
    return found[int(0.025 * DRAWS)], found[int(0.975 * DRAWS) - 1]


def mann_whitney(ours, theirs):
    """Two-sided p-value (normal approximation, ties corrected) and the chance that a random run
    of ours is faster than a random run of theirs."""
    both = sorted([(v, 0) for v in ours] + [(v, 1) for v in theirs])
    ranks, ties, i = [0.0] * len(both), 0.0, 0
    while i < len(both):
        j = i
        while j + 1 < len(both) and both[j + 1][0] == both[i][0]:
            j += 1
        for k in range(i, j + 1):
            ranks[k] = (i + j) / 2 + 1
        ties += (j - i + 1) ** 3 - (j - i + 1)
        i = j + 1
    n1, n2 = len(ours), len(theirs)
    u = sum(r for r, (_, who) in zip(ranks, both) if who == 0) - n1 * (n1 + 1) / 2
    n = n1 + n2
    spread = math.sqrt(n1 * n2 / 12 * ((n + 1) - ties / (n * (n - 1))))
    z = (u - n1 * n2 / 2) / spread if spread else 0.0
    p = math.erfc(abs(z) / math.sqrt(2))
    return p, 1 - u / (n1 * n2)


def read(folder):
    """Per case: run times (s), engine time per step (s), statuses, and starts and ends."""
    cases = defaultdict(lambda: {"total": [], "engine_step": [], "status": [], "start": [], "end": []})
    with open(os.path.join(folder, "runs.csv")) as file:
        for row in csv.DictReader(file):
            case = cases[row["label"] or row["flow"]]
            case["status"].append(row["status"])
            if not row["total"]:
                continue
            total, steps = float(row["total"]), int(row["steps"] or 0)
            case["total"].append(total)
            case["start"].append(float(row["started"]))
            case["end"].append(float(row["started"]) + total)
            if steps:
                case["engine_step"].append((total - float(row["service_sum"] or 0)) / steps)
    return cases


def expected(case):
    return "COMPENSATED" if "failing" in case else "COMPLETED"


def rate(case):
    return len(case["end"]) / (max(case["end"]) - min(case["start"])) if len(case["end"]) > 1 else None


def ms(value):
    return f"{value * 1000:.1f}"


def span(low, high):
    return f"{ms(low)}–{ms(high)}"


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--ours", required=True, help="speed.sh results of the choreography engine")
    parser.add_argument("--theirs", required=True, help="speed.sh results of the orchestrated version")
    parser.add_argument("--out", required=True, help="the Markdown report to write")
    args = parser.parse_args()
    ours, theirs = read(args.ours), read(args.theirs)
    names = sorted(set(ours) & set(theirs))
    rng = random.Random(SEED)
    p50 = lambda values: percentile(values, .5)
    p95 = lambda values: percentile(values, .95)

    lines = ["# Choreography vs orchestration: run times with 95% confidence intervals", "",
             "Times in milliseconds. *Ratio* is ours divided by theirs: below 1 we are faster. "
             "*Ours faster* is the chance that a random run of ours beats a random run of theirs.", "",
             "| Case | Runs (ours / theirs) | p50 ours | p50 theirs | p50 ratio | p95 ours | p95 theirs | "
             "p95 ratio | Ours faster | p-value |",
             "|---|---|---|---|---|---|---|---|---|---|"]
    checks = defaultdict(dict)
    for name in names:
        a, b = ours[name]["total"], theirs[name]["total"]
        if len(a) < 2 or len(b) < 2:
            continue
        a50, b50 = interval(a, p50, rng), interval(b, p50, rng)
        a95, b95 = interval(a, p95, rng), interval(b, p95, rng)
        r50, r95 = ratio_interval(a, b, p50, rng), ratio_interval(a, b, p95, rng)
        p, faster = mann_whitney(a, b)
        lines.append(
            f"| {name} | {len(a)} / {len(b)} | {ms(p50(a))} ({span(*a50)}) | {ms(p50(b))} ({span(*b50)}) | "
            f"{p50(a) / p50(b):.2f} ({r50[0]:.2f}–{r50[1]:.2f}) | {ms(p95(a))} ({span(*a95)}) | "
            f"{ms(p95(b))} ({span(*b95)}) | {p95(a) / p95(b):.2f} ({r95[0]:.2f}–{r95[1]:.2f}) | "
            f"{faster:.0%} | {'<0.001' if p < 0.001 else f'{p:.3f}'} |")
        checks[name]["p50"] = verdict(r50, 1.0)
        checks[name]["p95"] = verdict(r95, 1.1)
        ra, rb = rate(ours[name]), rate(theirs[name])
        checks[name]["rate"] = ("pass" if ra >= rb else "fail", f"{ra:.1f} vs {rb:.1f}") if ra and rb else ("", "")
        right = sum(s == expected(name) for s in ours[name]["status"])
        checks[name]["correct"] = ("pass" if right == len(ours[name]["status"]) else "fail",
                                   f"{right}/{len(ours[name]['status'])}")
        steps = ours[name]["engine_step"]
        if steps and "slow" not in name and "failing" not in name:
            low, high = interval(steps, p50, rng)
            checks[name]["engine_step"] = verdict((low / 0.010, high / 0.010), 1.0, f"{ms(p50(steps))} ({span(low, high)})")

    lines += ["", "In brackets: the 95% confidence interval.", "",
              "## SLO checks for the choreography engine", "",
              "| SLO | Target |", "|---|---|"]
    lines += [f"| {title} | {target} |" for title, _, target in SLOS]
    lines += ["", "*Pass* means the whole confidence interval meets the target, *fail* means none of it "
              "does, and *unsure* means the interval crosses the target, so more runs are needed to tell.", "",
              "| Case | " + " | ".join(title for title, _, _ in SLOS) + " |",
              "|---|" + "---|" * len(SLOS)]
    for name in names:
        if name in checks:
            cells = [" ".join(part for part in checks[name].get(key, ("", "")) if part) for _, key, _ in SLOS]
            lines.append(f"| {name} | " + " | ".join(cells) + " |")
    lines += ["", "The engine-time SLO is left out of the slowed and failing cases: there the time is "
              "the services' delay or the retries, not the engine's work.", "",
              "## How far to trust these numbers", "",
              f"- Intervals: bootstrap, {DRAWS} draws, seed {SEED}; p-values: Mann-Whitney, two-sided.",
              "- Under load (rate 10 and 20) runs queue behind each other, so they are not independent; "
              "the intervals there are narrower than they should be.",
              "- Runs per second is one number per test, so it has no interval; repeating each test "
              "would give one.",
              "- Each system ran once, on one shared 2-CPU machine. The intervals cover chance within a "
              "test, not a different day or machine.", ""]
    with open(args.out, "w") as out:
        out.write("\n".join(lines))
    print(f"{len(checks)} cases compared -> {args.out}")


def verdict(bounds, target, shown=None):
    """pass when the whole interval is at or under the target, fail when it is all over it."""
    low, high = bounds
    word = "pass" if high <= target else "fail" if low > target else "unsure"
    return word, shown or f"{low:.2f}–{high:.2f}"


if __name__ == "__main__":
    main()
