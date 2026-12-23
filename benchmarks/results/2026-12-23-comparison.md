# Choreography vs orchestration: run times with 95% confidence intervals

Times in milliseconds. *Ratio* is ours divided by theirs: below 1 we are faster. *Ours faster* is the chance that a random run of ours beats a random run of theirs.

| Case | Runs (ours / theirs) | p50 ours | p50 theirs | p50 ratio | p95 ours | p95 theirs | p95 ratio | Ours faster | p-value |
|---|---|---|---|---|---|---|---|---|---|
| chain-10 | 100 / 100 | 191.8 (188.9–196.2) | 508.4 (499.5–530.4) | 0.38 (0.36–0.39) | 221.9 (215.5–227.1) | 1026.2 (839.4–1033.1) | 0.22 (0.21–0.27) | 100% | <0.001 |
| chain-5 | 100 / 100 | 102.5 (100.3–104.8) | 256.4 (254.8–258.0) | 0.40 (0.39–0.41) | 121.8 (116.2–123.2) | 293.1 (280.5–429.3) | 0.42 (0.28–0.44) | 99% | <0.001 |
| checkout-failing-branch | 30 / 30 | 2126.7 (2123.0–2131.7) | 2351.8 (2340.6–2358.4) | 0.90 (0.90–0.91) | 2144.4 (2134.5–2179.6) | 2392.5 (2367.7–2452.5) | 0.90 (0.87–0.92) | 100% | <0.001 |
| checkout-one-at-a-time | 100 / 100 | 128.0 (124.5–132.2) | 272.9 (267.0–277.4) | 0.47 (0.45–0.49) | 177.4 (161.0–223.6) | 333.3 (304.3–441.7) | 0.53 (0.40–0.68) | 99% | <0.001 |
| checkout-rate-1 | 30 / 30 | 113.2 (110.5–119.6) | 245.3 (241.5–248.5) | 0.46 (0.45–0.49) | 137.7 (127.2–160.1) | 265.0 (255.3–287.1) | 0.52 (0.47–0.62) | 100% | <0.001 |
| checkout-rate-10 | 300 / 300 | 1346.6 (1202.8–1435.0) | 12986.9 (12134.7–13990.9) | 0.10 (0.09–0.11) | 2927.6 (2537.8–3860.1) | 21314.9 (20646.2–21982.9) | 0.14 (0.12–0.18) | 96% | <0.001 |
| checkout-rate-2 | 60 / 60 | 109.1 (107.3–113.4) | 239.8 (234.9–243.5) | 0.46 (0.44–0.48) | 135.1 (119.9–159.1) | 266.6 (257.6–363.6) | 0.51 (0.36–0.61) | 100% | <0.001 |
| checkout-rate-20 | 600 / 600 | 27653.1 (26949.7–28749.1) | 18564.4 (17649.8–19440.8) | 1.49 (1.41–1.59) | 36011.2 (35041.1–38844.8) | 30416.8 (29500.2–31261.0) | 1.18 (1.13–1.28) | 26% | <0.001 |
| checkout-rate-5 | 150 / 150 | 102.4 (100.3–104.8) | 385.7 (362.0–409.9) | 0.27 (0.25–0.28) | 130.4 (119.3–133.0) | 669.2 (586.1–770.3) | 0.19 (0.17–0.22) | 100% | <0.001 |
| checkout-slow-services | 50 / 50 | 494.6 (491.6–495.9) | 659.4 (653.1–663.4) | 0.75 (0.74–0.76) | 531.4 (506.3–594.1) | 697.3 (674.6–931.0) | 0.76 (0.55–0.86) | 100% | <0.001 |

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
| chain-10 | pass 100/100 | pass 6.2 (6.1–6.2) | pass 0.36–0.39 | pass 0.21–0.27 | pass 4.7 vs 1.7 |
| chain-5 | pass 100/100 | pass 6.2 (6.2–6.4) | pass 0.39–0.41 | pass 0.28–0.44 | pass 8.1 vs 3.5 |
| checkout-failing-branch | pass 30/30 |  | pass 0.90–0.91 | pass 0.87–0.92 | pass 0.5 vs 0.4 |
| checkout-one-at-a-time | pass 100/100 | pass 3.7 (3.2–4.5) | pass 0.45–0.49 | pass 0.40–0.68 | pass 6.3 vs 3.3 |
| checkout-rate-1 | pass 30/30 | pass 2.6 (2.2–3.0) | pass 0.45–0.49 | pass 0.47–0.62 | pass 1.0 vs 1.0 |
| checkout-rate-10 | pass 300/300 | unsure 39.2 (9.1–60.1) | pass 0.09–0.11 | pass 0.12–0.18 | pass 9.6 vs 5.9 |
| checkout-rate-2 | pass 60/60 | pass 2.1 (1.8–2.3) | pass 0.44–0.48 | pass 0.36–0.61 | pass 2.0 vs 2.0 |
| checkout-rate-20 | pass 600/600 | fail 5149.6 (4992.5–5305.4) | fail 1.41–1.59 | fail 1.13–1.28 | pass 10.1 vs 6.0 |
| checkout-rate-5 | pass 150/150 | pass 1.2 (0.9–1.4) | pass 0.25–0.28 | pass 0.17–0.22 | pass 5.0 vs 5.0 |
| checkout-slow-services | pass 50/50 |  | pass 0.74–0.76 | pass 0.55–0.86 | pass 1.9 vs 1.5 |

The engine-time SLO is left out of the slowed and failing cases: there the time is the services' delay or the retries, not the engine's work.

## How far to trust these numbers

- Intervals: bootstrap, 2000 draws, seed 1; p-values: Mann-Whitney, two-sided.
- Under load (rate 10 and 20) runs queue behind each other, so they are not independent; the intervals there are narrower than they should be.
- Runs per second is one number per test, so it has no interval; repeating each test would give one.
- Each system ran once, on one shared 2-CPU machine. The intervals cover chance within a test, not a different day or machine.
