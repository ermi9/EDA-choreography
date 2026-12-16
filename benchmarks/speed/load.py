"""Starts runs of one flow and writes when each started and how it ended.

    python3 load.py --engine http://localhost --flow checkout --runs 50 --out runs.csv
    python3 load.py --engine http://localhost --flow checkout --runs 300 --rate 10 --out runs.csv

Without --rate, runs go one at a time: the next starts when the last has ended. With --rate, runs
start at that many per second whatever happens to the earlier ones, as real traffic would.

It needs only the two calls any system under test offers: POST /api/flows/{flow}/runs, which
answers {"correlationId": ...}, and GET /api/runs/{id}, which answers {"status": ...}. The times
it writes are this machine's, and only say when a run was started and when its end was seen; the
timing events give the exact times.
"""
import argparse
import csv
import json
import sys
import threading
import time
import urllib.error
import urllib.request

ENDED = {"COMPLETED", "COMPENSATED", "PARKED"}
REFUSED = "REFUSED"


def call(method, url, body=None):
    data = json.dumps(body).encode() if body is not None else None
    request = urllib.request.Request(url, data, {"Content-Type": "application/json"}, method=method)
    with urllib.request.urlopen(request, timeout=30) as response:
        return json.loads(response.read() or b"{}")


class System:
    def __init__(self, base):
        self.base = base.rstrip("/")

    def start(self, flow, given):
        """The run's id, or None when the system refused to start it, such as a 503 while its
        first service is not live."""
        try:
            return call("POST", f"{self.base}/api/flows/{flow}/runs", given)["correlationId"]
        except urllib.error.HTTPError as error:
            print(f"start refused: {error.code} {error.read().decode(errors='replace')}", file=sys.stderr)
            return None

    def status(self, run):
        return call("GET", f"{self.base}/api/runs/{run}")["status"]


def one_at_a_time(system, flow, given, runs, within, look_every):
    for _ in range(runs):
        started = time.time()
        run = system.start(flow, given)
        if run is None:
            yield f"refused-{started:.6f}", started, time.time(), REFUSED
            continue
        status = "RUNNING"
        while status not in ENDED and time.time() - started < within:
            time.sleep(look_every)
            status = system.status(run)
        yield run, started, time.time(), status


def at_a_rate(system, flow, given, runs, rate, within, look_every):
    pending, done, lock = {}, [], threading.Lock()
    starting = True

    def watch():
        while starting or pending:
            with lock:
                waiting = list(pending.items())
            for run, started in waiting:
                status = system.status(run)
                if status in ENDED or time.time() - started > within:
                    with lock:
                        del pending[run]
                        done.append((run, started, time.time(), status))
            time.sleep(look_every)

    watcher = threading.Thread(target=watch)
    watcher.start()
    first = time.time()
    for i in range(runs):
        time.sleep(max(0.0, first + i / rate - time.time()))
        started = time.time()
        run = system.start(flow, given)
        if run is None:
            with lock:
                done.append((f"refused-{started:.6f}", started, time.time(), REFUSED))
            continue
        with lock:
            pending[run] = started
    starting = False
    watcher.join()
    return sorted(done, key=lambda row: row[1])


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--engine", required=True, help="base URL of the system under test")
    parser.add_argument("--flow", required=True)
    parser.add_argument("--runs", type=int, default=50)
    parser.add_argument("--warmup", type=int, default=10, help="runs first started and marked, to be left out")
    parser.add_argument("--rate", type=float, help="runs started per second; one at a time without it")
    parser.add_argument("--input", default="{}", help="the run's input, as JSON")
    parser.add_argument("--within", type=float, default=120, help="seconds before a run counts as stuck")
    parser.add_argument("--label", default="", help="written beside each run, such as the case's name")
    parser.add_argument("--out", required=True)
    args = parser.parse_args()

    system, given = System(args.engine), json.loads(args.input)
    rows = list(one_at_a_time(system, args.flow, given, args.warmup, args.within, 0.05))
    if args.rate:
        rows += at_a_rate(system, args.flow, given, args.runs, args.rate, args.within, 0.5)
    else:
        rows += one_at_a_time(system, args.flow, given, args.runs, args.within, 0.02)

    with open(args.out, "w", newline="") as out:
        writer = csv.writer(out)
        writer.writerow(["run", "label", "flow", "warmup", "started", "seen_ended", "status"])
        for i, (run, started, ended, status) in enumerate(rows):
            writer.writerow([run, args.label, args.flow, int(i < args.warmup), f"{started:.6f}", f"{ended:.6f}",
                             status if status in ENDED or status == REFUSED else "STUCK"])
    refused = sum(1 for row in rows if row[3] == REFUSED)
    stuck = sum(1 for row in rows if row[3] not in ENDED) - refused
    print(f"{args.label or args.flow}: {len(rows) - args.warmup} runs (+{args.warmup} warm-up), "
          f"{refused} refused, {stuck} stuck")
    if args.runs == 1 and args.warmup == 0 and (refused or stuck):
        sys.exit(1)


if __name__ == "__main__":
    main()
