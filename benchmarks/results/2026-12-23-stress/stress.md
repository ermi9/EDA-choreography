# Stress test: more services

Each flow goes through every one of n services, each doing nothing, so what grows is the engine's share. Times in milliseconds, 95% confidence intervals in brackets.

## One run at a time

| Services | Runs | Ended right | p50 run | p95 run | Engine per step, p50 |
|---|---|---|---|---|---|
| 1 | 50 | 50/50 | 26.6 (25.4–28.0) | 39.0 (31.6–203.5) | 10.8 (9.5–11.8) |
| 5 | 50 | 50/50 | 111.5 (108.5–116.8) | 141.1 (133.7–145.1) | 7.6 (7.2–9.1) |
| 10 | 50 | 50/50 | 211.8 (206.2–219.2) | 277.3 (240.1–338.0) | 8.5 (7.4–9.4) |
| 20 | 50 | 50/50 | 453.8 (434.9–466.6) | 609.7 (526.8–1062.1) | 8.7 (8.1–9.6) |

## Under load

| Services | Runs | Ended right | Started per s | Finished per s | p50 run | p95 run |
|---|---|---|---|---|---|---|
| 1 | 200 | 200/200 | 10.0 | 10.0 | 23.9 (23.4–24.5) | 33.5 (30.7–34.6) |
| 5 | 200 | 200/200 | 10.1 | 10.0 | 121.5 (119.1–123.3) | 170.8 (160.3–188.8) |
| 10 | 200 | 200/200 | 10.0 | 8.1 | 3401.3 (2896.4–3901.5) | 6946.5 (6530.3–7510.0) |
| 20 | 200 | 200/200 | 10.0 | 4.4 | 17525.5 (14846.2–18697.1) | 29345.0 (27966.8–31051.6) |

## What it used

Each container's highest sample during that size, added up over the engines' containers.

| Services | Engines CPU % | Engines memory MiB | Engines threads | Kafka CPU % | Kafka memory MiB |
|---|---|---|---|---|---|
| 1 | 111 | 1119 | 1167 | 59 | 1018 |
| 5 | 123 | 1215 | 1457 | 36 | 1440 |
| 10 | 122 | 1349 | 1854 | 132 | 2073 |
| 20 | 143 | 1491 | 2585 | 44 | 3019 |

100% CPU is one core; the machine has 2. *Finished per s* below *started per s* means runs were piling up.
