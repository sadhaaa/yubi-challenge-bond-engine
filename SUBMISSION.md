Problem Number & Title: Problem 1 – High-Precision Bond Pricing Engine

Candidate Name: Sadha Pa

Institution & Roll Identifier: VIT Vellore | 23BDS0298

GitHub Repository Link: https://github.com/sadhaaa/yubi-challenge-bond-enginegit

Target Commit Hash: 76bda169073980c621554a2f4f47b27fd8f92474

## 1 Problem Definition

Build a deterministic, high-throughput bond pricing engine that prices from explicit term-sheet conventions (day count, schedule, business-day and stub rules) and from market data (a zero-rate curve plus spread), and quantifies price sensitivity. Results must be reproducible. "Price elasticity of demand" is ambiguous, so I implement two readings: price–yield sensitivity (duration, convexity, DV01) and demand elasticity, a log-log OLS fit of traded quantity on price.

## 2 Solution Approach

User flow: POST bond terms and a yield to /price (dirty, clean, accrued); a target price to /yield (YTM); /risk (duration, convexity, DV01); /curve/price and /spread/z (curve price, Z-spread); /price/batch (many bonds, per-item errors); /elasticity (price–quantity pairs). `make run` builds the container and smoke-tests every endpoint.

Trade-offs: BigDecimal (DECIMAL128) is the exact reference; the double path is 7.6× faster in JMH and available via `?mode=fast`, agreeing within 1e-8. Year fractions use the bond's day count per coupon interval, not a w+k−1 shortcut that fails on actual-day conventions.

## 3 User Interface Design

No GUI: a JSON REST API with one error schema.

## 4 System Architecture & Technical Approach

Spring Boot controllers and DTOs call a plain-Java core with no Spring imports (enforced by a test): day count, calendar, schedule, cash flow, pricing, solver, risk, curve, elasticity. Core objects are immutable and calculators stateless, hence thread-safe.

Dirty price = Σ CFₖ / (1 + y/f)^(f·Tₖ), Tₖ the cumulative day-count year fraction from settlement; clean = dirty − accrued. Curve price uses DF(t) = (1 + (z(t)+s)/m)^(−m·t), linearly interpolated zero rates, flat extrapolation. YTM and Z-spread solve price(x) − target = 0 by bracketed Newton–Raphson with bisection fallback; price is monotone in yield. Elasticity fits ln Q = α + β ln P by OLS (β is the elasticity). Batches use a 4-thread pool with a 128-slot queue, preserving order and isolating item failures.

## 5 Invariants, Concurrency & Edge Conditions

Invariants tested (127 tests, jqwik properties, 90 QuantLib 1.44 golden-vector rows): par price when coupon equals yield; price strictly decreases as yield rises; price→yield→price round trip; schedule dates increase and end at maturity; identical results across repeated runs and 1, 4 and 16 threads; BigDecimal and double agree within 1e-8; flat curve with s=0 matches the yield price within 1e-12; Z-spread round trip within 1e-10.

Edge cases: yields down to y > −f; maturity from 1 day to 100 years; 29 February settlement; month-end anchors; unreachable prices give a 422 solver error; malformed requests, wrong method, content type or path give 400, 404, 405 or 415, never 500; a 100,000-bond batch keeps order with zero errors.

## 6 Empirical Benchmarks & Performance Metrics

JMH 1.37, JDK 21.0.13.1, one fork, one 1 s warm-up, two 1 s measurements, one thread. Machine: Intel Core i5-10210U @ 1.60GHz, 4 cores / 8 threads, 8 GB RAM, Windows 11 Home. Short run: indicative figures.

| Workload                | Average (us/op) | p50 (us/op) | p99 (us/op) |
| ----------------------- | --------------: | ----------: | ----------: |
| Single bond, BigDecimal |         466.988 |     345.088 |    1004.186 |
| Single bond, double     |          61.352 |      47.168 |     183.808 |
| Batch of 64, BigDecimal |         420.828 |     466.944 |     623.616 |
| Batch of 64, double     |          65.694 |      63.680 |     124.608 |

Stress test, Linux container (Xeon 2.10 GHz, 4 vCPU, 16 GB, Ubuntu 24.04): 100,000 mixed bonds through the batch service in 3,941 ms (25,374 bonds/s), order preserved, zero errors.

## 7 Trade-Off Analysis & Scalability Limits

A 10× load extrapolates to about 40 s at 25,374 bonds/s, linear extrapolation, not measured. Expected bottlenecks: BigDecimal pow (7.6× slower than double in JMH), one CompletableFuture per item, whole-request JSON buffering, no batch-size cap. Remediation: default bulk pricing to the parity-tested `?mode=fast` path (2.6× faster end-to-end in a 100,000-bond same-run test), stream batches, cache schedules per term sheet, scale stateless instances horizontally.

## 8 AI Assistance Audit Log

I used Claude (Anthropic) for planning, prompt design and review, Google Antigravity with Gemini for the base code, and Claude Code for curve pricing, fast mode, stress tests, CI and documentation updates.

**Incident 1 (logic flaw):** Generated solver tests used a `-1.9999999999` lower bound, assuming semiannual frequency (`f = 2`), but `BondPricer` requires `y > -f`. An annual-bond test threw `InvalidBondException`. `YieldSolver.solve` now derives the floor `-f` from the bond's frequency, clamps `lo` to `-f + 1e-10`, and falls back to bisection when Newton leaves the bracket. Regression tests cover frequencies 1, 2, 4 and 12.

**Incident 2 (test flaw):** Three API tests failed because a `Double` JSON matcher received a `BigDecimal` from Spring. I added `JsonResponseAssertions.jsonNumberCloseTo`, comparing any `Number` as `BigDecimal` within tolerance.
