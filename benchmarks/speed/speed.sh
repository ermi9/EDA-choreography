#!/usr/bin/env bash
# Runs every speed case against a running engine stack and writes the tables.
#
#   benchmarks/speed/speed.sh                  every case
#   benchmarks/speed/speed.sh checkout chain   only cases whose name starts with these
#
# The engines must run with TIMING=true, and the sample services with FAULTS=on (for the slow
# and failing cases). Each case starts on the services' fresh data: they are recreated with
# empty volumes first, so stock never runs out and no case inherits a bigger database.
#
#   ENGINE           the system under test            (http://localhost)
#   KAFKA            the Kafka container               (choreography-kafka-1)
#   SAMPLE_SERVICES  the sample-services checkout      (../sample-services, beside this repo)
#   OUT              where results go                  (benchmarks/results/<date>-<time>)
#   SCALE            multiplies every case's run count (1)
#   SYSTEM           engine, or temporal for the orchestrated version            (engine)
#   TEMPORAL         the temporal-orchestrated checkout, for SYSTEM=temporal    (beside this repo)
#
# To compare two systems' results, with confidence intervals and the SLO checks:
#   python3 benchmarks/speed/compare.py --ours <engine OUT> --theirs <temporal OUT> --out comparison.md
#
# For SYSTEM=temporal, stop the engine stack with `docker compose stop` (not down, which removes
# the network the services share) and set ENGINE=http://localhost:8090.
set -euo pipefail

here=$(cd "$(dirname "$0")" && pwd)
ENGINE=${ENGINE:-http://localhost}
KAFKA=${KAFKA:-choreography-kafka-1}
SAMPLE_SERVICES=${SAMPLE_SERVICES:-$here/../../../sample-services}
OUT=${OUT:-$here/../results/$(date +%Y%m%d-%H%M%S)}
SCALE=${SCALE:-1}
SYSTEM=${SYSTEM:-engine}
TEMPORAL=${TEMPORAL:-$here/../../../temporal-orchestrated}
ORDER='"customer": "ada", "sku": "pen", "quantity": 1'
mkdir -p "$OUT"

wanted() {
  [ ${#selected[@]} -eq 0 ] && return 0
  for prefix in "${selected[@]}"; do [[ $1 == "$prefix"* ]] && return 0; done
  return 1
}

put_flow() {
  curl -fsS -X PUT "$ENGINE/api/flows/$(basename "$1" .bpmn)" -H 'Content-Type: application/xml' \
    --data-binary "@$1" > /dev/null
}

fresh_services() {
  docker compose -f "$SAMPLE_SERVICES/compose.yml" down -v --remove-orphans > /dev/null 2>&1
  # Let discovery notice they are gone (about 18 s), or it marks the new ones down mid-case. The
  # orchestrated version calls the services directly, so it has nothing to wait for.
  [ "$SYSTEM" = temporal ] || sleep 25
  FAULTS=on docker compose -f "$SAMPLE_SERVICES/compose.yml" up -d > /dev/null 2>&1
  # Ready once a run goes through every service of the case's flow. Until discovery reports the
  # recreated services live, the engine refuses to start one.
  for _ in $(seq 60); do
    python3 "$here/load.py" --engine "$ENGINE" --flow "$1" --runs 1 --warmup 0 --within 120 \
      --input "{$ORDER}" --out "$OUT/ready.csv" --label ready > /dev/null 2>&1 && return 0
    sleep 2
  done
  echo "the services of $1 did not come back" >&2
  return 1
}

# case <name> <flow> <runs> [rate] [extra input]
run_case() {
  local name=$1 flow=$2 runs=$(( $3 * SCALE )) rate=${4:-} extra=${5:-}
  wanted "$name" || return 0
  fresh_services "$flow"
  python3 "$here/load.py" --engine "$ENGINE" --flow "$flow" --runs "$runs" --warmup 10 \
    ${rate:+--rate "$rate"} --input "{$ORDER${extra:+, $extra}}" --label "$name" --out "$OUT/runs-$name.csv"
}

selected=("$@")
for flow in "$here"/flows/*.bpmn "$SAMPLE_SERVICES"/flows/checkout.bpmn; do put_flow "$flow"; done

slow=$(printf '{"at": "%s", "kind": "slow", "ms": 100}, ' inventory payment shipping orders)
run_case checkout-one-at-a-time checkout 100
run_case checkout-slow-services checkout 50 "" "\"faults\": [${slow%, }]"
for rate in 1 2 5 10 20; do run_case "checkout-rate-$rate" checkout $(( rate * 30 )) "$rate"; done
for length in 1 5 10; do run_case "chain-$length" "chain-$length" 100; done
run_case checkout-failing-branch checkout 30 "" '"faults": [{"at": "shipping", "kind": "error"}]'

# The timing producers send without waiting; give the last events a moment to land.
sleep 5
if [ "$SYSTEM" = temporal ]; then
  # The worker's own events, and what the Temporal server recorded of each run.
  cp "$OUT"/runs-*.csv "$TEMPORAL/timings/"
  docker compose -f "$TEMPORAL/compose.yml" exec -T orchestrator sh -c \
    'java -cp orchestrator.jar com.eda.orchestrated.ExportTimings /timings/runs-*.csv' > "$OUT/history.jsonl"
  cat "$TEMPORAL/timings/worker.jsonl" "$OUT/history.jsonl" > "$OUT/timings.jsonl"
  rm -f "$TEMPORAL"/timings/runs-*.csv
else
  docker exec "$KAFKA" /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 \
    --topic choreography.timings --from-beginning --timeout-ms 15000 > "$OUT/timings.jsonl" 2> /dev/null || true
fi
python3 "$here/report.py" --timings "$OUT/timings.jsonl" --runs "$OUT/runs-*.csv" --out "$OUT"
