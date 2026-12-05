# High-Precision Bond Pricing Engine

## 1. What the project does

This Java 21 application prices fixed-rate, zero-coupon, and amortizing bonds. It provides HTTP JSON endpoints for price, yield-to-maturity, risk, price elasticity, and batch pricing. The core also provides BigDecimal reference calculations and a double calculation path.

Golden-vector data was generated with QuantLib **1.44**. The golden-vector test checks all 90 CSV rows; the test suite currently reports 127 passing tests in the latest run.

## 2. Architecture

```mermaid
flowchart LR
    C[HTTP JSON client] --> API[Spring Boot controllers and DTOs]
    API --> MAP[Request mapping and validation]
    MAP --> CORE[Bond engine]
    CORE --> SCHED[Schedules and cash flows]
    CORE --> PRICE[BigDecimal and double pricing]
    CORE --> RISK[Risk measures]
    CORE --> SOLVER[YTM solver]
    CORE --> ELASTIC[Elasticity]
    PRICE --> API
    RISK --> API
    SOLVER --> API
    ELASTIC --> API
```

The API layer translates and validates requests. The core packages implement schedules, cash flows, pricing, risk, yield solving, and elasticity. Batch requests use a bounded executor and preserve item order in the response.

## 3. Technology stack

- Java 21 and Maven.
- Spring Boot 3.5.16 for the HTTP API.
- JUnit Jupiter 5.11.4 and jqwik 1.9.3 for tests and generated valid-bond properties.
- JMH 1.37 for performance measurements.
- QuantLib 1.44 as the source of the checked-in golden vectors.

## 4. How to run

The Docker workflow needs Docker and GNU Make. Run `make run` (host port 8080; override with `make run HOST_PORT=8090`).

```bash
make run
```

`make run` builds the multi-stage image, starts the application, waits for a successful `/price` response, sends the saved requests for all endpoints, prints the recorded benchmark summary, and removes the container. The image tags are pinned in the Dockerfile and smoke-run script. `HOST_PORT` defaults to 8080.

To run the test suite with Maven and Java 21 available on `PATH`:

```powershell
make test
```

## 5. Example API request and response

`data/sample-price.json` contains the following request for `POST /price`:

```json
{
  "bond": {
    "bondType": "FIXED_RATE",
    "faceValue": 100,
    "couponRate": 0.05,
    "couponFrequency": 1,
    "issueDate": "2024-01-01",
    "settlementDate": "2024-01-01",
    "maturityDate": "2026-01-01",
    "dayCountConvention": "ACT/ACT-ISDA",
    "businessDayConvention": "UNADJUSTED",
    "calendar": "WEEKEND_ONLY"
  },
  "yield": 0.05
}
```

With settlement on issue, annual coupons, annual compounding, and coupon rate equal to yield, the response is:

```json
{
  "status": "SUCCESS",
  "dirtyPrice": 100.000000,
  "cleanPrice": 100.000000,
  "accruedInterest": 0.000000
}
```

The request files in `data/` show the exact DTO field names for price, risk, yield, elasticity, and batch endpoints.

### Curve pricing and Z-spread endpoints

`POST /curve/price` prices a bond off a zero-rate curve plus a flat spread, and `POST /spread/z` solves the Z-spread that reprices a bond to a target dirty price. Zero rates are nominal annual rates compounded at the bond's coupon frequency, interpolated linearly and flat-extrapolated beyond the curve ends, with extrapolation flagged by `extrapolated=true`. Each cash flow is discounted by `DF(t) = (1 + (z(t)+s)/m)^(-m*t)`, where `z(t)` is the curve rate, `s` the spread, and `m` the coupon frequency.

```bash
curl -s -H "Content-Type: application/json" --data-binary @data/sample-curve-price.json http://localhost:8080/curve/price
```

```bash
curl -s -H "Content-Type: application/json" --data-binary @data/sample-zspread.json http://localhost:8080/spread/z
```

Run the batch stress test with:

```bash
mvn -B test -Dtest=StressAndAdversarialTest -Dstress.size=100000
```

### Fast calculation mode

`POST /price` and `POST /price/batch` accept an optional `?mode=` query parameter (`reference` or `fast`, case-insensitive; default `reference`). `mode=fast` uses the IEEE-754 double calculation path, which agrees with the BigDecimal reference path within `1e-8` absolute tolerance. The chosen mode is echoed in the `X-Calc-Mode` response header.

```bash
curl -s -H "Content-Type: application/json" --data-binary @data/sample-price.json "http://localhost:8080/price?mode=fast"
```

## 6. How to run tests

Run `mvn clean test` or `make test`. The suite covers API validation and batch behavior; pricing, risk, solver, and elasticity examples; edge cases and invariants; randomized valid-bond properties; BigDecimal/double parity; and all 90 QuantLib golden-vector rows. The in the latest run reported 109 tests, 0 failures, 0 errors, and 0 skipped. Named invariants INV-01 to INV-07 and the existing property tests are catalogued in docs/INVARIANTS.md.

## 7. Benchmark results

These values are recorded from a JMH 1.37 run. Run settings shown in that output: one fork, one warmup iteration of one second, two measurement iterations of one second, and one thread. Values retain JMH's reported units and precision.

| Workload | Throughput (ops/us) | Average (us/op) | Sample p50 (us/op) | Sample p99 (us/op) |
|---|---:|---:|---:|---:|
| Schedule cache hit | 71.907 | 0.015 | ≈0 | 0.100 |
| Schedule generation without cache | 1.983 | 0.570 | 0.600 | 2.100 |
| Batch pricing, BigDecimal | 0.002 | 420.828 | 466.944 | 623.616 |
| Batch pricing, double | 0.016 | 65.694 | 63.680 | 124.608 |
| Single bond, BigDecimal | 0.003 | 466.988 | 345.088 | 1004.186 |
| Single bond, double | 0.020 | 61.352 | 47.168 | 183.808 |

The author machine used to run this submission is an Intel(R) Xeon(R) Processor @ 2.10GHz with 4 cores / 4 threads, 16 GB RAM, running Ubuntu 24.04.5 LTS (Linux 6.18.44).
