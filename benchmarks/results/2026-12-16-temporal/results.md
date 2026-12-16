# Speed results

Times in milliseconds, from the engines' timing events; warm-up runs left out.

## Whole runs

| Case | Runs | Completed | Undone | Other | p50 | p95 | p99 | Max | Runs/s | Engine per step, p50 |
|---|---|---|---|---|---|---|---|---|---|---|
| chain-1 | 100 | 100 | 0 | 0 | 68.9 | 78.2 | 223.0 | 223.0 | 11.1 | 56.6 |
| chain-10 | 100 | 100 | 0 | 0 | 508.4 | 1026.2 | 1035.7 | 1035.7 | 1.7 | 37.2 |
| chain-5 | 100 | 100 | 0 | 0 | 256.4 | 293.1 | 542.8 | 542.8 | 3.5 | 38.6 |
| checkout-failing-branch | 30 | 0 | 30 | 0 | 2351.8 | 2392.5 | 2452.5 | 2452.5 | 0.4 | 574.3 |
| checkout-one-at-a-time | 100 | 100 | 0 | 0 | 272.9 | 333.3 | 605.2 | 605.2 | 3.3 | 35.6 |
| checkout-rate-1 | 30 | 30 | 0 | 0 | 245.3 | 265.0 | 287.1 | 287.1 | 1.0 | 31.4 |
| checkout-rate-10 | 300 | 300 | 0 | 0 | 12986.9 | 21314.9 | 23461.0 | 25101.6 | 5.9 | 2544.6 |
| checkout-rate-2 | 60 | 60 | 0 | 0 | 239.8 | 266.6 | 363.6 | 363.6 | 2.0 | 30.5 |
| checkout-rate-20 | 600 | 600 | 0 | 0 | 18564.4 | 30416.8 | 34084.9 | 35500.5 | 6.0 | 3650.1 |
| checkout-rate-5 | 150 | 150 | 0 | 0 | 385.7 | 669.3 | 806.3 | 1008.4 | 5.0 | 52.1 |
| checkout-slow-services | 50 | 50 | 0 | 0 | 659.4 | 697.3 | 931.0 | 931.0 | 1.5 | 14.3 |

Engine per step is the run's time less its services' time, shared over its steps. It is exact for flows without forks; with a fork, branches overlap and it is lower.

## Steps

Median, then 95th percentile.

| Case | Step | Service | Visits | Waiting | Before | Service | After |
|---|---|---|---|---|---|---|---|
| chain-1 | relay | relay | 100 | 38.1 / 43.8 | 0.0 / 0.1 | 11.5 / 16.6 | 18.1 / 22.2 |
| chain-10 | Task_relay_1 | relay | 100 | 39.2 / 72.2 | 0.0 / 0.1 | 13.4 / 20.1 | 18.7 / 42.7 |
| chain-10 | Task_relay_2 | relay | 100 | 16.6 / 46.5 | 0.0 / 0.2 | 12.4 / 17.5 | 18.9 / 41.4 |
| chain-10 | Task_relay_3 | relay | 100 | 14.5 / 47.3 | 0.0 / 0.1 | 12.5 / 17.1 | 19.0 / 41.5 |
| chain-10 | Task_relay_4 | relay | 100 | 14.1 / 46.6 | 0.0 / 0.2 | 12.2 / 16.2 | 18.9 / 40.8 |
| chain-10 | Task_relay_5 | relay | 100 | 14.3 / 46.8 | 0.0 / 0.2 | 12.1 / 18.7 | 19.1 / 41.2 |
| chain-10 | Task_relay_6 | relay | 100 | 14.2 / 46.0 | 0.0 / 0.2 | 12.1 / 19.0 | 18.9 / 39.5 |
| chain-10 | Task_relay_7 | relay | 100 | 14.1 / 47.7 | 0.0 / 0.1 | 12.3 / 17.8 | 18.8 / 41.2 |
| chain-10 | Task_relay_8 | relay | 100 | 14.6 / 47.3 | 0.0 / 0.1 | 12.4 / 19.5 | 19.6 / 43.2 |
| chain-10 | Task_relay_9 | relay | 100 | 14.9 / 47.8 | 0.0 / 0.2 | 12.2 / 18.6 | 19.7 / 42.3 |
| chain-10 | Task_relay_10 | relay | 100 | 14.9 / 47.7 | 0.0 / 0.1 | 12.4 / 18.0 | 19.5 / 43.1 |
| chain-5 | Task_relay_1 | relay | 100 | 38.3 / 45.6 | 0.0 / 0.1 | 11.8 / 17.7 | 18.4 / 22.9 |
| chain-5 | Task_relay_2 | relay | 100 | 15.8 / 20.3 | 0.0 / 0.1 | 11.8 / 18.9 | 18.6 / 23.4 |
| chain-5 | Task_relay_3 | relay | 100 | 13.7 / 16.7 | 0.0 / 0.1 | 11.8 / 16.5 | 18.3 / 24.1 |
| chain-5 | Task_relay_4 | relay | 100 | 13.9 / 18.7 | 0.0 / 0.1 | 11.9 / 18.4 | 18.4 / 23.8 |
| chain-5 | Task_relay_5 | relay | 100 | 13.9 / 19.5 | 0.0 / 0.1 | 11.9 / 18.3 | 18.5 / 25.7 |
| checkout-failing-branch | inventory | inventory | 30 | 40.2 / 51.3 | 0.0 / 0.2 | 13.1 / 20.6 | 2292.8 / 2338.5 |
| checkout-failing-branch | Task_charge | payment | 30 | 22.9 / 32.9 | 0.0 / 0.7 | 20.0 / 24.0 | 19.5 / 25.4 |
| checkout-failing-branch | shipping | shipping | 30 | 22.2 / 30.9 | 2028.2 / 2034.2 | 2.0 / 2.3 | 69.4 / 80.8 |
| checkout-failing-branch | Task_loyalty | payment | 30 | 14.3 / 17.8 | 0.0 / 0.1 | 14.7 / 20.5 | 2133.0 / 2157.7 |
| checkout-one-at-a-time | inventory | inventory | 100 | 43.3 / 65.2 | 0.1 / 1.0 | 14.8 / 20.0 | 22.1 / 34.9 |
| checkout-one-at-a-time | Task_charge | payment | 100 | 22.5 / 33.6 | 0.1 / 0.8 | 24.6 / 31.5 | 28.3 / 45.2 |
| checkout-one-at-a-time | shipping | shipping | 100 | 23.6 / 33.1 | 0.1 / 1.0 | 20.8 / 26.9 | 28.1 / 40.7 |
| checkout-one-at-a-time | Task_loyalty | payment | 100 | 15.9 / 23.8 | 0.1 / 1.1 | 15.9 / 22.1 | 22.2 / 29.1 |
| checkout-one-at-a-time | orders | orders | 100 | 15.3 / 19.2 | 0.1 / 0.5 | 15.7 / 22.4 | 21.4 / 28.5 |
| checkout-rate-1 | inventory | inventory | 30 | 40.9 / 46.2 | 0.1 / 0.6 | 13.5 / 19.6 | 19.1 / 24.2 |
| checkout-rate-1 | Task_charge | payment | 30 | 20.0 / 25.1 | 0.1 / 0.7 | 22.3 / 29.4 | 27.9 / 48.0 |
| checkout-rate-1 | shipping | shipping | 30 | 22.0 / 30.1 | 0.1 / 0.2 | 17.6 / 24.7 | 25.5 / 31.3 |
| checkout-rate-1 | Task_loyalty | payment | 30 | 13.9 / 20.7 | 0.1 / 0.4 | 14.3 / 23.2 | 18.5 / 22.6 |
| checkout-rate-1 | orders | orders | 30 | 13.8 / 16.7 | 0.1 / 0.2 | 13.7 / 20.1 | 18.9 / 23.0 |
| checkout-rate-10 | inventory | inventory | 300 | 3201.3 / 9001.9 | 0.0 / 0.4 | 36.3 / 97.8 | 392.2 / 1186.9 |
| checkout-rate-10 | Task_charge | payment | 300 | 1935.7 / 5310.6 | 0.0 / 0.3 | 46.4 / 177.6 | 395.7 / 1276.1 |
| checkout-rate-10 | shipping | shipping | 300 | 2202.1 / 5477.1 | 0.0 / 0.4 | 38.0 / 94.6 | 434.4 / 1305.9 |
| checkout-rate-10 | Task_loyalty | payment | 300 | 1842.3 / 5284.9 | 0.0 / 0.4 | 44.8 / 186.2 | 472.4 / 1463.2 |
| checkout-rate-10 | orders | orders | 300 | 798.2 / 5040.2 | 0.0 / 0.6 | 47.1 / 176.5 | 508.3 / 1565.8 |
| checkout-rate-2 | inventory | inventory | 60 | 39.4 / 51.6 | 0.1 / 0.3 | 12.7 / 21.5 | 18.9 / 23.1 |
| checkout-rate-2 | Task_charge | payment | 60 | 21.3 / 28.3 | 0.1 / 0.3 | 22.6 / 29.8 | 27.1 / 45.4 |
| checkout-rate-2 | shipping | shipping | 60 | 19.3 / 34.2 | 0.1 / 0.3 | 19.1 / 25.6 | 23.9 / 29.1 |
| checkout-rate-2 | Task_loyalty | payment | 60 | 13.4 / 17.7 | 0.1 / 0.2 | 13.4 / 21.3 | 18.1 / 23.1 |
| checkout-rate-2 | orders | orders | 60 | 13.6 / 17.8 | 0.1 / 0.2 | 13.3 / 20.6 | 18.2 / 22.0 |
| checkout-rate-20 | inventory | inventory | 600 | 6516.4 / 14951.2 | 0.0 / 0.4 | 37.9 / 87.7 | 405.0 / 722.2 |
| checkout-rate-20 | Task_charge | payment | 600 | 2582.7 / 7091.8 | 0.0 / 0.4 | 44.2 / 140.0 | 424.2 / 813.3 |
| checkout-rate-20 | shipping | shipping | 600 | 2408.7 / 7031.0 | 0.0 / 0.3 | 37.7 / 88.9 | 450.0 / 874.6 |
| checkout-rate-20 | Task_loyalty | payment | 600 | 2732.1 / 6840.8 | 0.0 / 0.5 | 47.3 / 162.7 | 421.8 / 758.8 |
| checkout-rate-20 | orders | orders | 600 | 2662.5 / 6925.0 | 0.0 / 0.3 | 46.6 / 296.9 | 424.5 / 768.7 |
| checkout-rate-5 | inventory | inventory | 150 | 66.0 / 123.1 | 0.0 / 0.2 | 20.8 / 37.5 | 26.9 / 58.1 |
| checkout-rate-5 | Task_charge | payment | 150 | 26.4 / 59.3 | 0.0 / 0.3 | 26.1 / 61.6 | 40.5 / 85.8 |
| checkout-rate-5 | shipping | shipping | 150 | 29.7 / 58.3 | 0.0 / 0.1 | 22.5 / 52.5 | 37.3 / 85.9 |
| checkout-rate-5 | Task_loyalty | payment | 150 | 23.0 / 49.0 | 0.0 / 0.3 | 20.1 / 45.0 | 27.6 / 66.5 |
| checkout-rate-5 | orders | orders | 150 | 22.7 / 54.7 | 0.0 / 0.3 | 22.2 / 55.8 | 32.0 / 66.8 |
| checkout-slow-services | inventory | inventory | 50 | 41.4 / 55.2 | 0.1 / 0.4 | 114.2 / 118.9 | 20.7 / 26.4 |
| checkout-slow-services | Task_charge | payment | 50 | 23.4 / 28.6 | 0.1 / 0.6 | 121.0 / 131.1 | 29.6 / 40.4 |
| checkout-slow-services | shipping | shipping | 50 | 19.9 / 28.3 | 0.1 / 0.2 | 117.4 / 126.3 | 25.6 / 32.1 |
| checkout-slow-services | Task_loyalty | payment | 50 | 15.3 / 27.9 | 0.1 / 0.5 | 115.4 / 127.4 | 20.4 / 28.7 |
| checkout-slow-services | orders | orders | 50 | 14.8 / 16.9 | 0.1 / 0.3 | 115.2 / 120.3 | 20.2 / 26.1 |

A visit with only a waiting time is a branch arriving at a join that the last branch fires.
