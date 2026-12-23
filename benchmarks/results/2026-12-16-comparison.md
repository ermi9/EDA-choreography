# Choreography vs orchestration: run times with 95% confidence intervals

Times in milliseconds. *Ratio* is ours divided by theirs: below 1 we are faster. *Ours faster* is the chance that a random run of ours beats a random run of theirs.

| Case | Runs (ours / theirs) | p50 ours | p50 theirs | p50 ratio | p95 ours | p95 theirs | p95 ratio | Ours faster | p-value |
|---|---|---|---|---|---|---|---|---|---|
| chain-1 | 100 / 100 | 20.2 (19.2–20.8) | 68.9 (67.9–69.7) | 0.29 (0.28–0.30) | 24.7 (23.2–28.2) | 78.2 (74.9–94.6) | 0.32 (0.26–0.36) | 100% | <0.001 |
| chain-10 | 100 / 100 | 189.8 (187.6–192.1) | 508.4 (500.6–530.4) | 0.37 (0.36–0.38) | 215.5 (208.5–224.3) | 1026.2 (706.6–1033.1) | 0.21 (0.20–0.26) | 100% | <0.001 |
| chain-5 | 100 / 100 | 94.5 (93.2–96.7) | 256.4 (254.6–257.9) | 0.37 (0.36–0.38) | 110.0 (104.5–114.1) | 293.1 (280.5–429.3) | 0.38 (0.26–0.40) | 100% | <0.001 |
| checkout-failing-branch | 30 / 30 | 2127.9 (2124.9–2135.7) | 2351.8 (2340.6–2358.4) | 0.90 (0.90–0.91) | 2150.9 (2142.4–2152.2) | 2392.5 (2363.3–2452.5) | 0.90 (0.88–0.91) | 100% | <0.001 |
| checkout-one-at-a-time | 100 / 100 | 119.6 (116.5–122.4) | 272.9 (267.0–277.4) | 0.44 (0.42–0.45) | 142.7 (136.2–162.9) | 333.3 (302.4–441.7) | 0.43 (0.32–0.51) | 100% | <0.001 |
| checkout-rate-1 | 30 / 30 | 107.7 (105.7–110.9) | 245.3 (241.5–248.5) | 0.44 (0.43–0.46) | 129.0 (117.8–401.6) | 265.0 (255.3–287.1) | 0.49 (0.42–1.55) | 97% | <0.001 |
| checkout-rate-10 | 300 / 300 | 1825.9 (1677.4–1925.7) | 12986.9 (12134.7–13948.3) | 0.14 (0.13–0.15) | 3071.7 (2753.3–3408.1) | 21314.9 (20646.2–21982.9) | 0.14 (0.13–0.16) | 95% | <0.001 |
| checkout-rate-2 | 60 / 60 | 113.8 (109.6–116.7) | 239.8 (234.9–243.5) | 0.47 (0.46–0.49) | 139.8 (127.0–440.2) | 266.6 (257.6–363.6) | 0.52 (0.38–1.70) | 98% | <0.001 |
| checkout-rate-20 | 600 / 600 | 27201.2 (26201.7–27878.0) | 18564.4 (17649.8–19421.5) | 1.47 (1.37–1.55) | 35871.1 (35033.1–37334.8) | 30416.8 (29552.6–31261.0) | 1.18 (1.13–1.24) | 27% | <0.001 |
| checkout-rate-5 | 150 / 150 | 111.5 (109.8–114.9) | 385.7 (362.0–409.9) | 0.29 (0.27–0.31) | 131.8 (124.0–155.0) | 669.2 (582.7–770.3) | 0.20 (0.17–0.23) | 100% | <0.001 |
| checkout-slow-services | 50 / 50 | 491.7 (490.0–497.1) | 659.4 (653.1–663.1) | 0.75 (0.74–0.75) | 522.1 (503.1–610.7) | 697.3 (674.8–931.0) | 0.75 (0.56–0.88) | 100% | <0.001 |

In brackets: the 95% confidence interval.

## SLO checks for the choreography engine

| SLO | Target |
|---|---|
| Runs end correctly | 100% of runs end as expected (completed, or undone when a step fails) |
| Engine time per step | p50 of 10 ms or less |
| Typical run (p50) | no slower than the orchestrated version |
| Slowest 5% (p95) | at most 10% slower than the orchestrated version |
| Runs per second | at least as many as the orchestrated version |

*Pass* means the whole confidence interval meets the target, *fail* means none of it does, and *unsure* means the interval crosses the target, so more runs are needed to tell.

| Case | Runs end correctly | Engine time per step | Typical run (p50) | Slowest 5% (p95) | Runs per second |
|---|---|---|---|---|---|
| chain-1 | pass 100/100 | pass 6.0 (5.9–6.1) | pass 0.28–0.30 | pass 0.26–0.36 | pass 28.1 vs 11.1 |
| chain-10 | pass 100/100 | pass 6.0 (6.0–6.1) | pass 0.36–0.38 | pass 0.20–0.26 | pass 4.8 vs 1.7 |
| chain-5 | pass 100/100 | pass 6.0 (6.0–6.1) | pass 0.36–0.38 | pass 0.26–0.40 | pass 8.8 vs 3.5 |
| checkout-failing-branch | pass 30/30 |  | pass 0.90–0.91 | pass 0.88–0.91 | pass 0.5 vs 0.4 |
| checkout-one-at-a-time | pass 100/100 | pass 2.2 (1.8–2.5) | pass 0.42–0.45 | pass 0.32–0.51 | pass 7.0 vs 3.3 |
| checkout-rate-1 | pass 30/30 | pass 2.3 (2.2–2.4) | pass 0.43–0.46 | unsure 0.42–1.55 | pass 1.0 vs 1.0 |
| checkout-rate-10 | pass 300/300 | fail 322.5 (294.8–345.2) | pass 0.13–0.15 | pass 0.13–0.16 | pass 9.5 vs 5.9 |
| checkout-rate-2 | pass 60/60 | pass 2.0 (1.8–2.3) | pass 0.46–0.49 | unsure 0.38–1.70 | pass 2.0 vs 2.0 |
| checkout-rate-20 | pass 600/600 | fail 5398.5 (5197.3–5536.9) | fail 1.37–1.55 | fail 1.13–1.24 | pass 10.1 vs 6.0 |
| checkout-rate-5 | pass 150/150 | pass 0.2 (-0.1–0.5) | pass 0.27–0.31 | pass 0.17–0.23 | pass 5.0 vs 5.0 |
| checkout-slow-services | pass 50/50 |  | pass 0.74–0.75 | pass 0.56–0.88 | pass 1.9 vs 1.5 |

The engine-time SLO is left out of the slowed and failing cases: there the time is the services' delay or the retries, not the engine's work.

## How far to trust these numbers

- Intervals: bootstrap, 2000 draws, seed 1; p-values: Mann-Whitney, two-sided.
- Under load (rate 10 and 20) runs queue behind each other, so they are not independent; the intervals there are narrower than they should be.
- Runs per second is one number per test, so it has no interval; repeating each test would give one.
- Each system ran once, on one shared 2-CPU machine. The intervals cover chance within a test, not a different day or machine.
