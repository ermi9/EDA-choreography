#!/usr/bin/env bash
# Stress test over the number of services: for each n, the system gets n relay services
# (relay-1 to relay-n, see sample-services RELAYS) and runs a flow through all n of them.
#
#   benchmarks/stress/stress.sh               n = 1 5 10 20 40
#   SIZES="1 10" benchmarks/stress/stress.sh
#
# Each size: 50 runs one at a time (how long a run takes), then RATE runs per second for
# SECONDS_AT_RATE seconds (whether it keeps up). Meanwhile `docker stats` samples every container's
# CPU, memory and thread count every 2 s. The engines must run with TIMING=true.
#
#   ENGINE, KAFKA, SAMPLE_SERVICES, OUT   as for benchmarks/speed/speed.sh
#   SIZES             the numbers of services                    (1 5 10 20 40)
#   RATE              runs started per second in the load part   (10)
#   SECONDS_AT_RATE   how long the load part lasts               (20)
set -euo pipefail

here=$(cd "$(dirname "$0")" && pwd)
speed=$here/../speed
ENGINE=${ENGINE:-http://localhost}
KAFKA=${KAFKA:-choreography-kafka-1}
SAMPLE_SERVICES=${SAMPLE_SERVICES:-$here/../../../sample-services}
OUT=${OUT:-$here/../results/stress-$(date +%Y%m%d-%H%M%S)}
SIZES=${SIZES:-1 5 10 20 40}
RATE=${RATE:-10}
SECONDS_AT_RATE=${SECONDS_AT_RATE:-20}
mkdir -p "$OUT/flows"

relays() {
  docker compose -f "$SAMPLE_SERVICES/compose.yml" down -v --remove-orphans > /dev/null 2>&1
  # Let discovery notice the old relays are gone (about 18 s), as speed.sh does.
  sleep 25
  RELAYS=$1 FAULTS=on docker compose -f "$SAMPLE_SERVICES/compose.yml" up -d > /dev/null 2>&1
  for _ in $(seq 90); do
    python3 "$speed/load.py" --engine "$ENGINE" --flow "services-$1" --runs 1 --warmup 0 --within 120 \
      --input '{}' --out "$OUT/ready.csv" --label ready > /dev/null 2>&1 && return 0
    sleep 2
  done
  echo "the $1 relays did not come up" >&2
  return 1
}

sample() {
  while :; do
    docker stats --no-stream --format "$(date +%s.%N),$1,{{.Name}},{{.CPUPerc}},{{.MemUsage}},{{.PIDs}}" >> "$OUT/stats.csv"
    sleep 2
  done
}

echo "at,size,container,cpu,memory,threads" > "$OUT/stats.csv"
for n in $SIZES; do
  python3 "$here/make_flow.py" "$n" > "$OUT/flows/services-$n.bpmn"
  curl -fsS -X PUT "$ENGINE/api/flows/services-$n" -H 'Content-Type: application/xml' \
    --data-binary "@$OUT/flows/services-$n.bpmn" > /dev/null
  relays "$n"
  sample "$n" & sampler=$!
  python3 "$speed/load.py" --engine "$ENGINE" --flow "services-$n" --runs 50 --warmup 10 --input '{}' \
    --label "services-$n-one-at-a-time" --out "$OUT/runs-services-$n-one.csv"
  python3 "$speed/load.py" --engine "$ENGINE" --flow "services-$n" --runs $(( RATE * SECONDS_AT_RATE )) \
    --warmup 10 --rate "$RATE" --input '{}' --label "services-$n-rate-$RATE" --out "$OUT/runs-services-$n-rate.csv"
  kill "$sampler"; wait "$sampler" 2> /dev/null || true
done

sleep 5
docker exec "$KAFKA" /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 \
  --topic choreography.timings --from-beginning --timeout-ms 15000 > "$OUT/timings.jsonl" 2> /dev/null || true
python3 "$speed/report.py" --timings "$OUT/timings.jsonl" --runs "$OUT/runs-*.csv" --out "$OUT"
python3 "$here/stress_report.py" --results "$OUT"
