# Speed results

Times in milliseconds, from the engines' timing events; warm-up runs left out.

## Whole runs

| Case | Runs | Completed | Undone | Other | p50 | p95 | p99 | Max | Runs/s | Engine per step, p50 |
|---|---|---|---|---|---|---|---|---|---|---|
| chain-1 | 100 | 0 | 0 | 100 |  |  |  |  |  |  |
| chain-10 | 100 | 100 | 0 | 0 | 191.8 | 221.9 | 230.2 | 230.2 | 4.7 | 6.2 |
| chain-5 | 100 | 100 | 0 | 0 | 102.5 | 121.8 | 282.4 | 282.4 | 8.1 | 6.2 |
| checkout-failing-branch | 30 | 0 | 30 | 0 | 2126.7 | 2144.4 | 2179.6 | 2179.6 | 0.5 | 519.9 |
| checkout-one-at-a-time | 100 | 100 | 0 | 0 | 128.0 | 177.4 | 501.9 | 501.9 | 6.3 | 3.7 |
| checkout-rate-1 | 30 | 30 | 0 | 0 | 113.2 | 137.7 | 160.1 | 160.1 | 1.0 | 2.6 |
| checkout-rate-10 | 300 | 300 | 0 | 0 | 1346.6 | 2927.6 | 5129.6 | 5499.2 | 9.6 | 39.2 |
| checkout-rate-2 | 60 | 60 | 0 | 0 | 109.1 | 135.1 | 159.1 | 159.1 | 2.0 | 2.2 |
| checkout-rate-20 | 600 | 600 | 0 | 0 | 27653.1 | 36011.3 | 41989.5 | 43187.0 | 10.1 | 5149.6 |
| checkout-rate-5 | 150 | 150 | 0 | 0 | 102.4 | 130.4 | 159.3 | 262.0 | 5.0 | 1.2 |
| checkout-slow-services | 50 | 50 | 0 | 0 | 494.6 | 531.4 | 594.1 | 594.1 | 1.9 | -17.1 |

Engine per step is the run's time less its services' time, shared over its steps. It is exact for flows without forks; with a fork, branches overlap and it is lower.

## Steps

Median, then 95th percentile.

| Case | Step | Service | Visits | Waiting | Before | Service | After |
|---|---|---|---|---|---|---|---|
| chain-10 | Task_relay_1 | relay | 102 | 0.4 / 1.0 | 0.0 / 0.0 | 13.7 / 17.8 | 5.5 / 6.1 |
| chain-10 | Task_relay_2 | relay | 100 | 0.4 / 5.1 | 0.0 / 0.3 | 13.1 / 17.7 | 5.5 / 6.3 |
| chain-10 | Task_relay_3 | relay | 100 | 0.4 / 1.3 | 0.0 / 0.0 | 12.8 / 19.2 | 5.6 / 6.1 |
| chain-10 | Task_relay_4 | relay | 100 | 0.4 / 5.0 | 0.0 / 0.0 | 13.6 / 19.6 | 5.6 / 6.0 |
| chain-10 | Task_relay_5 | relay | 100 | 0.4 / 0.8 | 0.0 / 0.0 | 13.3 / 21.1 | 5.5 / 6.4 |
| chain-10 | Task_relay_6 | relay | 100 | 0.4 / 0.9 | 0.0 / 0.0 | 13.2 / 18.7 | 5.6 / 6.1 |
| chain-10 | Task_relay_7 | relay | 100 | 0.5 / 1.0 | 0.0 / 0.0 | 11.6 / 17.3 | 5.6 / 6.1 |
| chain-10 | Task_relay_8 | relay | 100 | 0.4 / 0.9 | 0.0 / 0.0 | 12.6 / 18.3 | 5.6 / 6.2 |
| chain-10 | Task_relay_9 | relay | 100 | 0.5 / 1.6 | 0.0 / 0.0 | 12.2 / 17.9 | 5.6 / 6.3 |
| chain-10 | Task_relay_10 | relay | 100 | 0.5 / 1.0 | 0.0 / 0.0 | 11.6 / 20.3 | 5.7 / 6.6 |
| chain-5 | Task_relay_1 | relay | 107 | 0.5 / 0.9 | 0.0 / 0.1 | 14.7 / 21.8 | 5.6 / 7.1 |
| chain-5 | Task_relay_2 | relay | 100 | 0.5 / 1.3 | 0.0 / 0.0 | 14.7 / 18.1 | 5.6 / 6.4 |
| chain-5 | Task_relay_3 | relay | 100 | 0.5 / 1.1 | 0.0 / 0.0 | 13.6 / 19.3 | 5.6 / 6.8 |
| chain-5 | Task_relay_4 | relay | 100 | 0.5 / 2.1 | 0.0 / 0.0 | 14.2 / 18.9 | 5.6 / 6.3 |
| chain-5 | Task_relay_5 | relay | 100 | 0.5 / 1.5 | 0.0 / 0.0 | 14.0 / 20.6 | 5.7 / 7.9 |
| checkout-failing-branch | inventory | inventory | 30 | 0.5 / 0.8 | 0.0 / 0.1 | 13.8 / 16.4 | 2112.3 / 2133.3 |
| checkout-failing-branch | Task_charge | payment | 31 | 0.3 / 0.7 | 0.4 / 1.9 | 16.6 / 21.9 | 5.6 / 6.0 |
| checkout-failing-branch | shipping | shipping | 31 | 0.4 / 0.7 | 2007.8 / 2010.0 |  |  |
| checkout-failing-branch | Task_loyalty | payment | 30 | 0.5 / 0.9 | 0.3 / 0.6 | 16.6 / 26.0 | 2042.4 / 2056.8 |
| checkout-failing-branch | orders | orders | 59 | 0.4 / 0.8 |  |  |  |
| checkout-failing-branch | orders |  | 3 |  |  |  |  |
| checkout-one-at-a-time | inventory | inventory | 113 | 0.7 / 2.1 | 0.1 / 0.2 | 17.1 / 25.5 | 13.5 / 18.5 |
| checkout-one-at-a-time | Task_charge | payment | 116 | 0.7 / 3.2 | 1.4 / 5.7 | 24.2 / 40.0 | 6.8 / 14.7 |
| checkout-one-at-a-time | shipping | shipping | 118 | 0.6 / 2.9 | 1.1 / 3.7 | 21.4 / 39.2 | 5.4 / 13.7 |
| checkout-one-at-a-time | orders | orders | 203 | 0.8 / 5.1 | 2.4 / 11.0 | 18.5 / 30.8 | 7.0 / 13.3 |
| checkout-one-at-a-time | Task_loyalty | payment | 100 | 1.4 / 4.0 | 1.7 / 6.9 | 21.0 / 38.9 | 6.6 / 10.2 |
| checkout-one-at-a-time | orders |  | 18 |  |  |  |  |
| checkout-rate-1 | inventory | inventory | 31 | 0.6 / 1.6 | 0.0 / 0.1 | 14.0 / 20.9 | 11.6 / 15.0 |
| checkout-rate-1 | Task_charge | payment | 35 | 0.4 / 0.8 | 0.6 / 1.7 | 21.7 / 26.6 | 5.9 / 8.4 |
| checkout-rate-1 | shipping | shipping | 32 | 0.5 / 1.3 | 0.6 / 1.4 | 17.9 / 23.4 | 4.1 / 6.5 |
| checkout-rate-1 | orders | orders | 60 | 0.5 / 1.9 | 1.3 / 4.0 | 17.0 / 26.3 | 5.9 / 8.0 |
| checkout-rate-1 | Task_loyalty | payment | 30 | 1.2 / 2.0 | 0.8 / 4.1 | 25.8 / 52.5 | 5.7 / 8.5 |
| checkout-rate-1 | orders |  | 1 |  |  |  |  |
| checkout-rate-10 | inventory | inventory | 326 | 0.7 / 2.4 | 0.0 / 0.0 | 34.0 / 47.2 | 11.3 / 14.0 |
| checkout-rate-10 | Task_charge | payment | 322 | 2.3 / 993.4 | 0.7 / 2.2 | 268.2 / 635.8 | 5.7 / 6.9 |
| checkout-rate-10 | shipping | shipping | 330 | 0.5 / 1.7 | 0.5 / 1.7 | 35.9 / 52.6 | 5.5 / 7.4 |
| checkout-rate-10 | Task_loyalty | payment | 300 | 2.0 / 955.8 | 0.6 / 2.2 | 257.8 / 632.1 | 5.7 / 7.0 |
| checkout-rate-10 | orders | orders | 600 | 0.8 / 274.7 | 1.4 / 4.5 | 270.1 / 674.9 | 5.8 / 8.2 |
| checkout-rate-10 | orders |  | 18 |  |  |  |  |
| checkout-rate-2 | inventory | inventory | 60 | 0.8 / 1.7 | 0.0 / 0.1 | 14.2 / 19.2 | 11.6 / 13.5 |
| checkout-rate-2 | Task_charge | payment | 63 | 0.4 / 0.9 | 0.5 / 1.1 | 22.7 / 36.4 | 5.9 / 7.2 |
| checkout-rate-2 | shipping | shipping | 65 | 0.5 / 1.3 | 0.6 / 1.2 | 18.2 / 30.3 | 4.2 / 6.6 |
| checkout-rate-2 | orders | orders | 121 | 0.5 / 1.5 | 1.1 / 2.7 | 17.2 / 30.6 | 5.8 / 7.4 |
| checkout-rate-2 | Task_loyalty | payment | 60 | 1.0 / 2.3 | 0.8 / 1.9 | 24.7 / 34.5 | 5.7 / 6.9 |
| checkout-rate-2 | orders |  | 5 |  |  |  |  |
| checkout-rate-20 | inventory | inventory | 641 | 3.1 / 4455.6 | 0.0 / 0.0 | 88.0 / 1362.0 | 11.2 / 15.1 |
| checkout-rate-20 | Task_charge | payment | 603 | 12289.1 / 18600.6 | 0.6 / 3.2 | 545.8 / 1354.8 | 5.7 / 8.1 |
| checkout-rate-20 | shipping | shipping | 633 | 1.4 / 3150.8 | 0.8 / 4.3 | 74.2 / 1060.5 | 5.5 / 7.9 |
| checkout-rate-20 | orders | orders | 1201 | 4.0 / 804.5 | 1.3 / 5.2 | 356.8 / 1265.3 | 5.9 / 9.2 |
| checkout-rate-20 | orders |  | 52 |  |  |  |  |
| checkout-rate-20 | Task_loyalty | payment | 600 | 12379.9 / 18658.2 | 0.4 / 2.5 | 360.1 / 1139.4 | 5.7 / 7.7 |
| checkout-rate-5 | inventory | inventory | 154 | 0.5 / 1.1 | 0.0 / 0.0 | 15.0 / 20.4 | 11.2 / 12.8 |
| checkout-rate-5 | Task_charge | payment | 166 | 0.3 / 0.5 | 0.3 / 0.7 | 18.5 / 31.2 | 5.6 / 6.3 |
| checkout-rate-5 | shipping | shipping | 157 | 0.4 / 0.7 | 0.4 / 0.8 | 20.3 / 29.8 | 4.6 / 5.9 |
| checkout-rate-5 | Task_loyalty | payment | 150 | 0.7 / 1.3 | 0.4 / 1.1 | 18.2 / 38.4 | 5.6 / 6.2 |
| checkout-rate-5 | orders | orders | 300 | 0.4 / 0.8 | 0.8 / 1.8 | 19.3 / 36.5 | 5.7 / 6.9 |
| checkout-rate-5 | orders |  | 6 |  |  |  |  |
| checkout-slow-services | inventory | inventory | 54 | 0.6 / 1.3 | 0.0 / 0.1 | 113.5 / 117.4 | 11.8 / 15.3 |
| checkout-slow-services | Task_charge | payment | 50 | 0.5 / 0.9 | 0.6 / 1.8 | 117.6 / 131.1 | 6.0 / 7.2 |
| checkout-slow-services | shipping | shipping | 57 | 0.5 / 1.0 | 0.7 / 2.7 | 117.1 / 132.6 | 2.8 / 6.9 |
| checkout-slow-services | Task_loyalty | payment | 50 | 1.1 / 2.3 | 0.8 / 2.1 | 115.4 / 121.8 | 6.0 / 7.2 |
| checkout-slow-services | orders | orders | 101 | 0.6 / 1.8 | 1.4 / 3.8 | 114.9 / 124.2 | 6.4 / 9.3 |
| checkout-slow-services | orders |  | 2 |  |  |  |  |

A visit with only a waiting time is a branch arriving at a join that the last branch fires.
