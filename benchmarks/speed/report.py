"""Turns timing events and the load script's runs into tables of where runs spend their time.

    python3 report.py --timings timings.jsonl --runs runs-*.csv --out results

Writes results/steps.csv (one row per visit of a step), results/runs.csv (one row per run) and
results/results.md (the tables). Warm-up runs are left out of all three.

Each visit of a step is split into
  waiting   handed on to the broker, until its engine picked it up
  before    picked up, until the service was called (the engine's own work, and any retries)
  service   called, until the service answered
  after     answered, until the engine had handed the run on to every next step

and a run's time is from its start being handed on until it completed or was undone. Every time
is taken from the engines' clocks, so the load script's own polling adds nothing.
"""
import argparse
import csv
import glob
import json
import os
from collections import defaultdict
from datetime import datetime

HANDED_ON = {"SENT", "COMPLETED", "UNDO_SENT", "COMPENSATED"}


def seconds(text):
    return datetime.fromisoformat(text.replace("Z", "+00:00")).timestamp()


def percentile(values, share):
    if not values:
        return None
    ordered = sorted(values)
    return ordered[min(len(ordered) - 1, max(0, round(share * len(ordered) + 0.5) - 1))]


def ms(value):
    return "" if value is None else f"{value * 1000:.1f}"


def read_runs(patterns):
    runs = {}
    for pattern in patterns:
        for path in sorted(glob.glob(pattern)):
            with open(path) as file:
                for row in csv.DictReader(file):
                    runs[row["run"]] = row
    return runs


def read_timings(path, wanted):
    events = defaultdict(list)
    with open(path) as file:
        for line in file:
            line = line.strip()
            if not line.startswith("{"):
                continue
            event = json.loads(line)
            if event["run"] in wanted:
                event["t"] = seconds(event["at"])
                events[event["run"]].append(event)
    for found in events.values():
        found.sort(key=lambda event: event["t"])
    return events


def visits(events):
    """Each time a step was handed on, and what its engine did with it then."""
    by_step = defaultdict(list)
    for event in events:
        if event["kind"] in ("SENT", "PICKED", "CALLED", "ANSWERED", "THREW", "GAVE_UP"):
            by_step[event["step"]].append(event)
    found = []
    for step, moments in by_step.items():
        visit = None
        for event in moments:
            if event["kind"] == "SENT" or visit is None:
                visit = {"step": step, "service": None, "sent": None, "picked": None, "called": None,
                         "answered": None, "tries": 0, "failed": False}
                found.append(visit)
            kind = event["kind"]
            if kind == "SENT":
                visit["sent"] = event["t"]
                continue
            visit["service"] = event["service"]
            if kind == "PICKED" and visit["picked"] is None:
                visit["picked"] = event["t"]
            elif kind == "CALLED":
                visit["called"], visit["tries"] = event["t"], visit["tries"] + 1
            elif kind == "ANSWERED":
                visit["answered"] = event["t"]
            elif kind in ("THREW", "GAVE_UP"):
                visit["failed"] = True
    for visit in found:
        visit["passed_on"] = passed_on(events, visit)
    return found


def passed_on(events, visit):
    """When the visit's engine handed on the last thing it sent after the service answered."""
    if visit["answered"] is None:
        return None
    last = None
    for event in events:
        if event["t"] < visit["answered"] or event["service"] != visit["service"]:
            continue
        if event["kind"] == "PICKED":
            break
        if event["kind"] in HANDED_ON:
            last = event["t"]
    return last


def between(start, end):
    return None if start is None or end is None else end - start


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--timings", required=True, help="the timing topic, one JSON event per line")
    parser.add_argument("--runs", nargs="+", required=True, help="the load script's CSV files (globs work)")
    parser.add_argument("--out", required=True)
    args = parser.parse_args()

    runs = {run: row for run, row in read_runs(args.runs).items() if row["warmup"] == "0"}
    events = read_timings(args.timings, runs.keys())
    os.makedirs(args.out, exist_ok=True)

    step_rows, run_rows = [], []
    for run, row in runs.items():
        found = events.get(run, [])
        start = next((e["t"] for e in found if e["kind"] == "SENT" and e["service"] == "start"), None)
        end = next((e["t"] for e in reversed(found) if e["kind"] in ("COMPLETED", "COMPENSATED")), None)
        steps = visits(found)
        for visit in steps:
            step_rows.append({
                "run": run, "label": row["label"], "step": visit["step"], "service": visit["service"] or "",
                "tries": visit["tries"], "failed": int(visit["failed"]),
                "waiting": between(visit["sent"], visit["picked"]),
                "before": between(visit["picked"], visit["called"]),
                "service_time": between(visit["called"], visit["answered"]),
                "after": between(visit["answered"], visit["passed_on"]),
            })
        called = [v for v in steps if v["called"] is not None]
        run_rows.append({
            "run": run, "label": row["label"], "flow": row["flow"], "status": row["status"],
            "started": start, "total": between(start, end), "steps": len(called),
            "service_sum": sum(between(v["called"], v["answered"]) or 0 for v in called),
            "events": len(found),
        })

    write_csv(os.path.join(args.out, "steps.csv"), step_rows, timed=("waiting", "before", "service_time", "after"))
    write_csv(os.path.join(args.out, "runs.csv"), run_rows, timed=("started", "total", "service_sum"))
    with open(os.path.join(args.out, "results.md"), "w") as out:
        out.write(tables(run_rows, step_rows))
    print(f"{len(run_rows)} runs, {len(step_rows)} step visits -> {args.out}/results.md")


def write_csv(path, rows, timed):
    if not rows:
        return
    with open(path, "w", newline="") as file:
        writer = csv.DictWriter(file, fieldnames=list(rows[0]))
        writer.writeheader()
        for row in rows:
            writer.writerow({key: (f"{value:.6f}" if key in timed and value is not None else
                                   "" if value is None else value) for key, value in row.items()})


def tables(run_rows, step_rows):
    lines = ["# Speed results", "", "Times in milliseconds, from the engines' timing events; warm-up runs left out.", ""]
    by_label = defaultdict(list)
    for row in run_rows:
        by_label[row["label"] or row["flow"]].append(row)

    lines += ["## Whole runs", "",
              "| Case | Runs | Completed | Undone | Other | p50 | p95 | p99 | Max | Runs/s | Engine per step, p50 |",
              "|---|---|---|---|---|---|---|---|---|---|---|"]
    for label, rows in by_label.items():
        totals = [r["total"] for r in rows if r["total"] is not None]
        status = defaultdict(int)
        for r in rows:
            status[r["status"]] += 1
        starts = [r["started"] for r in rows if r["started"] is not None]
        ends = [r["started"] + r["total"] for r in rows if r["total"] is not None]
        rate = len(ends) / (max(ends) - min(starts)) if len(ends) > 1 else None
        per_step = [(r["total"] - r["service_sum"]) / r["steps"] for r in rows
                    if r["total"] is not None and r["steps"]]
        lines.append(f"| {label} | {len(rows)} | {status['COMPLETED']} | {status['COMPENSATED']} | "
                     f"{len(rows) - status['COMPLETED'] - status['COMPENSATED']} | "
                     f"{ms(percentile(totals, .5))} | {ms(percentile(totals, .95))} | {ms(percentile(totals, .99))} | "
                     f"{ms(max(totals) if totals else None)} | {'' if rate is None else f'{rate:.1f}'} | "
                     f"{ms(percentile(per_step, .5))} |")
    lines += ["", "Engine per step is the run's time less its services' time, shared over its steps. It is exact "
              "for flows without forks; with a fork, branches overlap and it is lower.", ""]

    lines += ["## Steps", "", "Median, then 95th percentile.", "",
              "| Case | Step | Service | Visits | Waiting | Before | Service | After |", "|---|---|---|---|---|---|---|---|"]
    by_step = defaultdict(list)
    for row in step_rows:
        by_step[(row["label"], row["step"], row["service"])].append(row)
    for (label, step, service), rows in by_step.items():
        def cell(key):
            values = [r[key] for r in rows if r[key] is not None]
            return f"{ms(percentile(values, .5))} / {ms(percentile(values, .95))}" if values else ""
        lines.append(f"| {label} | {step} | {service} | {len(rows)} | {cell('waiting')} | {cell('before')} | "
                     f"{cell('service_time')} | {cell('after')} |")
    lines += ["", "A visit with only a waiting time is a branch arriving at a join that the last branch fires.", ""]
    return "\n".join(lines)


if __name__ == "__main__":
    main()
