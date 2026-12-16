# Speed results

Times in milliseconds, from the engines' timing events; warm-up runs left out.

## Whole runs

| Case | Runs | Completed | Undone | Other | p50 | p95 | p99 | Max | Runs/s | Engine per step, p50 |
|---|---|---|---|---|---|---|---|---|---|---|
| chain-1 | 100 | 100 | 0 | 0 | 20.2 | 24.7 | 30.2 | 30.2 | 28.1 | 6.0 |
| chain-10 | 100 | 100 | 0 | 0 | 189.8 | 215.5 | 243.5 | 243.5 | 4.8 | 6.0 |
| chain-5 | 100 | 100 | 0 | 0 | 94.5 | 110.0 | 118.7 | 118.7 | 8.8 | 6.0 |
| checkout-failing-branch | 30 | 0 | 30 | 0 | 2127.9 | 2150.9 | 2152.2 | 2152.2 | 0.5 | 520.3 |
| checkout-one-at-a-time | 100 | 100 | 0 | 0 | 119.6 | 142.7 | 257.7 | 257.7 | 7.0 | 2.2 |
| checkout-rate-1 | 30 | 30 | 0 | 0 | 107.7 | 129.0 | 401.6 | 401.6 | 1.0 | 2.3 |
| checkout-rate-10 | 300 | 300 | 0 | 0 | 1825.9 | 3071.7 | 3651.0 | 3765.2 | 9.5 | 322.5 |
| checkout-rate-2 | 60 | 60 | 0 | 0 | 113.8 | 139.8 | 440.2 | 440.2 | 2.0 | 2.0 |
| checkout-rate-20 | 600 | 600 | 0 | 0 | 27201.2 | 35871.1 | 38497.4 | 38923.3 | 10.1 | 5398.5 |
| checkout-rate-5 | 150 | 150 | 0 | 0 | 111.5 | 131.8 | 222.0 | 264.1 | 5.0 | 0.2 |
| checkout-slow-services | 50 | 50 | 0 | 0 | 491.7 | 522.1 | 610.7 | 610.7 | 1.9 | -17.4 |

Engine per step is the run's time less its services' time, shared over its steps. It is exact for flows without forks; with a fork, branches overlap and it is lower.

## Steps

Median, then 95th percentile.

| Case | Step | Service | Visits | Waiting | Before | Service | After |
|---|---|---|---|---|---|---|---|
| chain-1 | relay | relay | 103 | 0.4 / 0.6 | 0.0 / 0.0 | 14.4 / 18.8 | 5.6 / 6.7 |
| chain-10 | Task_relay_1 | relay | 101 | 0.3 / 0.7 | 0.0 / 0.0 | 13.7 / 22.3 | 5.5 / 6.1 |
| chain-10 | Task_relay_2 | relay | 100 | 0.5 / 0.8 | 0.0 / 0.0 | 13.3 / 18.7 | 5.5 / 5.9 |
| chain-10 | Task_relay_3 | relay | 100 | 0.4 / 0.8 | 0.0 / 0.0 | 11.1 / 16.2 | 5.5 / 5.9 |
| chain-10 | Task_relay_4 | relay | 100 | 0.4 / 0.6 | 0.0 / 0.0 | 13.0 / 17.9 | 5.5 / 5.9 |
| chain-10 | Task_relay_5 | relay | 100 | 0.4 / 1.0 | 0.0 / 0.0 | 13.2 / 19.1 | 5.5 / 5.8 |
| chain-10 | Task_relay_6 | relay | 100 | 0.4 / 0.9 | 0.0 / 0.0 | 11.5 / 19.4 | 5.5 / 5.8 |
| chain-10 | Task_relay_7 | relay | 100 | 0.4 / 0.9 | 0.0 / 0.0 | 11.2 / 17.9 | 5.5 / 5.8 |
| chain-10 | Task_relay_8 | relay | 100 | 0.4 / 0.8 | 0.0 / 0.0 | 12.0 / 16.7 | 5.5 / 5.8 |
| chain-10 | Task_relay_9 | relay | 100 | 0.4 / 1.0 | 0.0 / 0.0 | 11.6 / 17.4 | 5.5 / 5.9 |
| chain-10 | Task_relay_10 | relay | 100 | 0.5 / 0.7 | 0.0 / 0.0 | 12.1 / 18.6 | 5.7 / 6.9 |
| chain-5 | Task_relay_1 | relay | 105 | 0.3 / 0.7 | 0.0 / 0.0 | 13.3 / 18.0 | 5.5 / 6.1 |
| chain-5 | Task_relay_2 | relay | 100 | 0.4 / 1.1 | 0.0 / 0.0 | 13.0 / 18.0 | 5.5 / 5.8 |
| chain-5 | Task_relay_3 | relay | 100 | 0.4 / 0.8 | 0.0 / 0.0 | 11.9 / 17.9 | 5.5 / 5.9 |
| chain-5 | Task_relay_4 | relay | 100 | 0.4 / 0.9 | 0.0 / 0.0 | 12.9 / 17.1 | 5.5 / 5.8 |
| chain-5 | Task_relay_5 | relay | 100 | 0.4 / 0.7 | 0.0 / 0.0 | 11.3 / 17.6 | 5.6 / 6.7 |
| checkout-failing-branch | inventory | inventory | 31 | 0.6 / 0.8 | 0.0 / 0.1 | 14.8 / 21.8 | 2114.5 / 2134.3 |
| checkout-failing-branch | Task_charge | payment | 32 | 0.4 / 0.8 | 0.4 / 0.7 | 17.2 / 26.2 | 5.6 / 6.2 |
| checkout-failing-branch | shipping | shipping | 33 | 0.4 / 1003.6 | 2007.6 / 2009.9 |  |  |
| checkout-failing-branch | Task_loyalty | payment | 30 | 0.5 / 3.1 | 0.3 / 1.2 | 17.2 / 24.0 | 2046.0 / 2064.2 |
| checkout-failing-branch | orders | orders | 60 | 0.5 / 1.0 |  |  |  |
| checkout-failing-branch | orders |  | 1 |  |  |  |  |
| checkout-one-at-a-time | inventory | inventory | 109 | 0.7 / 2.0 | 0.0 / 0.1 | 16.2 / 22.1 | 11.9 / 16.2 |
| checkout-one-at-a-time | Task_charge | payment | 105 | 0.4 / 1.5 | 0.7 / 3.3 | 24.5 / 45.8 | 6.1 / 8.5 |
| checkout-one-at-a-time | shipping | shipping | 116 | 0.4 / 1.5 | 0.7 / 1.7 | 22.1 / 43.1 | 4.4 / 7.4 |
| checkout-one-at-a-time | Task_loyalty | payment | 100 | 1.2 / 3.0 | 1.0 / 3.2 | 21.1 / 40.6 | 5.8 / 8.0 |
| checkout-one-at-a-time | orders | orders | 201 | 0.6 / 2.0 | 1.6 / 4.3 | 19.5 / 30.4 | 6.1 / 8.5 |
| checkout-one-at-a-time | orders |  | 7 |  |  |  |  |
| checkout-rate-1 | inventory | inventory | 31 | 0.6 / 0.9 | 0.0 / 0.1 | 13.1 / 21.4 | 11.4 / 12.2 |
| checkout-rate-1 | Task_charge | payment | 31 | 0.4 / 0.5 | 0.4 / 1.4 | 21.5 / 25.4 | 5.9 / 7.0 |
| checkout-rate-1 | shipping | shipping | 36 | 0.5 / 0.7 | 0.6 / 1.4 | 17.5 / 21.0 | 3.8 / 5.7 |
| checkout-rate-1 | Task_loyalty | payment | 30 | 1.0 / 1.6 | 0.7 / 2.4 | 29.0 / 36.1 | 5.7 / 7.4 |
| checkout-rate-1 | orders | orders | 60 | 0.5 / 1.6 | 1.1 / 2.9 | 16.9 / 24.6 | 5.7 / 7.1 |
| checkout-rate-1 | orders |  | 2 |  |  |  |  |
| checkout-rate-10 | inventory | inventory | 322 | 0.6 / 1.8 | 0.0 / 0.0 | 20.1 / 51.7 | 11.1 / 14.1 |
| checkout-rate-10 | Task_charge | payment | 304 | 786.8 / 1546.8 | 0.4 / 1.7 | 43.5 / 83.3 | 5.6 / 7.0 |
| checkout-rate-10 | shipping | shipping | 343 | 0.4 / 1.5 | 0.4 / 2.1 | 28.3 / 49.5 | 5.4 / 6.4 |
| checkout-rate-10 | Task_loyalty | payment | 300 | 774.9 / 1557.2 | 0.4 / 1.9 | 38.5 / 81.6 | 5.6 / 6.6 |
| checkout-rate-10 | orders | orders | 600 | 4.8 / 85.5 | 1.1 / 3.2 | 54.1 / 86.7 | 5.8 / 7.9 |
| checkout-rate-10 | orders |  | 12 |  |  |  |  |
| checkout-rate-2 | inventory | inventory | 61 | 0.7 / 1.3 | 0.0 / 0.1 | 13.6 / 39.3 | 11.4 / 13.6 |
| checkout-rate-2 | Task_charge | payment | 64 | 0.4 / 1.3 | 0.4 / 1.8 | 21.6 / 29.5 | 5.9 / 7.4 |
| checkout-rate-2 | shipping | shipping | 66 | 0.4 / 1.1 | 0.5 / 1.8 | 17.9 / 25.5 | 3.6 / 6.2 |
| checkout-rate-2 | orders | orders | 120 | 0.5 / 1.5 | 1.0 / 2.4 | 17.5 / 24.5 | 5.7 / 7.6 |
| checkout-rate-2 | Task_loyalty | payment | 60 | 1.0 / 2.6 | 0.7 / 1.8 | 30.5 / 47.5 | 5.6 / 7.1 |
| checkout-rate-2 | orders |  | 2 |  |  |  |  |
| checkout-rate-20 | inventory | inventory | 603 | 1757.3 / 3532.4 | 0.0 / 0.1 | 39.5 / 68.9 | 11.0 / 17.1 |
| checkout-rate-20 | Task_charge | payment | 600 | 11112.9 / 21735.4 | 0.4 / 2.0 | 35.6 / 94.7 | 5.5 / 6.6 |
| checkout-rate-20 | shipping | shipping | 662 | 3.1 / 80.5 | 0.7 / 2.5 | 41.3 / 66.1 | 5.2 / 6.9 |
| checkout-rate-20 | Task_loyalty | payment | 600 | 12843.1 / 16044.5 | 0.3 / 1.4 | 39.4 / 101.6 | 5.6 / 6.6 |
| checkout-rate-20 | orders | orders | 1202 | 17.6 / 111.9 | 1.1 / 3.4 | 39.0 / 102.2 | 5.8 / 7.8 |
| checkout-rate-20 | orders |  | 31 |  |  |  |  |
| checkout-rate-5 | inventory | inventory | 153 | 0.6 / 1.2 | 0.0 / 0.0 | 15.1 / 19.5 | 11.3 / 12.0 |
| checkout-rate-5 | Task_charge | payment | 157 | 0.4 / 0.8 | 0.4 / 1.1 | 22.2 / 41.3 | 5.6 / 6.6 |
| checkout-rate-5 | shipping | shipping | 163 | 0.4 / 0.7 | 0.5 / 1.4 | 26.2 / 41.2 | 4.2 / 6.1 |
| checkout-rate-5 | orders | orders | 300 | 0.5 / 1.2 | 0.8 / 2.2 | 17.7 / 38.3 | 5.7 / 6.9 |
| checkout-rate-5 | Task_loyalty | payment | 150 | 0.8 / 1.7 | 0.5 / 1.7 | 21.0 / 37.6 | 5.6 / 6.2 |
| checkout-rate-5 | orders |  | 9 |  |  |  |  |
| checkout-slow-services | inventory | inventory | 52 | 0.6 / 1.2 | 0.0 / 0.0 | 113.0 / 121.7 | 11.7 / 13.0 |
| checkout-slow-services | Task_charge | payment | 53 | 0.4 / 0.7 | 0.6 / 1.8 | 117.3 / 124.3 | 5.9 / 7.2 |
| checkout-slow-services | shipping | shipping | 63 | 0.5 / 1.9 | 0.7 / 1.8 | 116.2 / 124.8 | 2.1 / 6.9 |
| checkout-slow-services | orders | orders | 100 | 0.6 / 2.0 | 1.2 / 2.7 | 115.1 / 132.9 | 5.9 / 7.5 |
| checkout-slow-services | Task_loyalty | payment | 50 | 1.1 / 1.9 | 0.7 / 2.6 | 115.1 / 125.2 | 5.8 / 6.5 |
| checkout-slow-services | orders |  | 2 |  |  |  |  |

A visit with only a waiting time is a branch arriving at a join that the last branch fires.
