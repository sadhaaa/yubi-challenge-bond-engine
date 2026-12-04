Problem Number & Title: Problem 1 – High-Precision Bond Pricing Engine
Candidate Name: Sadha Pa
Institution & Roll Identifier: VIT Vellore | 23BDS0298
GitHub Repository Link: [PLACEHOLDER]
Target Commit Hash: [PLACEHOLDER]

## 1 Problem Definition

I built a Java 21 bond engine.

## 2 Solution Approach

I submit JSON bond terms and price or yield; validation returns pricing, risk, or yield. BigDecimal favors precision; double supports parity checks.

## 3 User Interface Design

I provide HTTP JSON endpoints; no graphical UI applies.

## 4 System Architecture & Technical Approach

I use Spring Boot 3.5.16 with date-based pricing and stateless core packages.

Curve pricing discounts cash flows off a zero-rate curve plus spread; a Z-spread solver recovers the spread for a target price.

## 5 Invariants, Concurrency & Edge Conditions

I enforce y > -f with a 1e-10 margin, choose an interior point if needed, reject bounds at or below -f, and bisect Newton exits. JSON assertions convert numbers to BigDecimal and check tolerance.

New invariants: a flat curve (s=0) matches the yield price within 1e-12, price falls as spread rises, and Z-spread round-trips within 1e-10. Adversarial tests confirm malformed requests to all seven POST endpoints return 400 or 422, never 500.

## 6 Empirical Benchmarks & Performance Metrics

I ran JMH 1.37 with one fork, one warmup iteration of one second, two measurement iterations of one second, and one thread. These are the exact summary scores from the pasted JMH output; units and precision are unchanged.

| Workload                          | Throughput (ops/us) | Average (us/op) | Sample p50 (us/op) | Sample p99 (us/op) |
| --------------------------------- | ------------------: | --------------: | -----------------: | -----------------: |
| Schedule cache hit                |              71.907 |           0.015 |                 ≈0 |              0.100 |
| Schedule generation without cache |               1.983 |           0.570 |              0.600 |              2.100 |
| Batch pricing, BigDecimal         |               0.002 |         420.828 |            466.944 |            623.616 |
| Batch pricing, double             |               0.016 |          65.694 |             63.680 |            124.608 |
| Single bond, BigDecimal           |               0.003 |         466.988 |            345.088 |           1004.186 |
| Single bond, double               |               0.020 |          61.352 |             47.168 |            183.808 |

JMH reported JDK 21.0.13.1 and OpenJDK 64-Bit Server VM 21.0.13.1+2-LTS. The pasted output did not report hardware model, core count, RAM, or exact OS version.

The author machine used to run this submission is an Intel(R) Core(TM) i5-10210U CPU @ 1.60GHz, 4 cores / 8 threads, 8 GB RAM, running Microsoft Windows 11 Home (10.0.26300).

Measured in a Linux container (Intel Xeon 2.10 GHz, 4 vCPU, 16 GB, Ubuntu 24.04), 100,000 bonds priced through the batch API in 3,941 ms (25,374 bonds/s), order preserved, zero errors.

## 7 Trade-Off Analysis & Scalability Limits

I did not test 10x. The 128-slot queue, CallerRunsPolicy, and schedule generation need profiling before I tune workers or caching.

## 8 AI Assistance Audit Log

I used Claude (Anthropic) for planning, prompt design, and reviewing output, and Google Antigravity with Gemini for code generation.

**Incident 1 (logic flaw):** Generated solver tests used a `-1.9999999999` lower bound assuming semiannual frequency (`f = 2`), whereas `BondPricer` requires `1 + y/f > 0` (`y > -f`). An annual bond test I added (`solvesZeroCouponAndAmortizingBondsOnCleanAndDirtyBases` in `YieldSolverTest.java`) threw `InvalidBondException`. In `YieldSolver.java`, `solve` computes `domainFloor = -f`, throws `YieldSolverException` if `maximumYield <= -f`, clamps `lo` to `-f + 1e-10` (or the valid midpoint), and falls back to bisection when Newton's stencil or step leaves `(lo, hi)`, the derivative is `< 1e-20`, or iterations exceed `maximumIterations`. Regression tests in `YieldSolverTest.java` (`clipsBelowMinusOneLowerBoundFor*Bonds`, `rejectsBracketOutsideYieldDomain`) cover frequencies 1, 2, 4, and 12 on clean and dirty bases.

**Incident 2 (test flaw):** Three API tests failed on type because a `Double` JSON matcher received `BigDecimal` from Spring despite accurate values. After verifying the numbers, I added `JsonResponseAssertions.jsonNumberCloseTo(String path, double expected, double tolerance)` (`toBigDecimal` helper), comparing any `Number` as `BigDecimal` within `tolerance` without loosening tolerances.
