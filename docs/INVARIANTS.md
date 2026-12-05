# Invariants catalogue

| ID | Invariant statement | Test (Class#method) |
|---|---|---|
| INV-01 | Clean price equals dirty minus accrued (within 1e-20) and dirty(clean) round-trips to the original dirty (within 1e-20) for every bond. | `NamedInvariantsTest#INV_01_cleanEqualsDirtyMinusAccrued` |
| INV-02 | A fixed-rate bond settling on a coupon date has zero accrued; every bond has accrued in [0, one full period coupon). | `NamedInvariantsTest#INV_02_accruedZeroOnCouponDate` |
| INV-03 | For each amortizing bond, principal paid across all generated cash flows sums exactly to face value. | `NamedInvariantsTest#INV_03_amortizingPrincipalSumsToFace` |
| INV-04 | Zero-coupon (30/360US, 2 years, freq 1, yield 0.05) dirty price equals face / 1.05^2 (within 1e-12). | `NamedInvariantsTest#INV_04_zeroCouponClosedForm` |
| INV-05 | That same zero-coupon bond has Macaulay duration 2.0 (within 1e-12). | `NamedInvariantsTest#INV_05_zeroCouponMacaulayEqualsMaturity` |
| INV-06 | Modified duration and convexity match a central finite difference (relative 1e-5) and DV01 matches the 1bp central difference (relative 1e-4). | `NamedInvariantsTest#INV_06_riskMatchesFiniteDifference` |
| INV-07 | Batch pricing a list and its reverse yields identical dirty, clean and accrued per bond. | `NamedInvariantsTest#INV_07_batchOrderInvariance` |
| Par pricing | Coupon equal to yield under consistent conditions prices at par. | `PricingInvariantTest#pricesAtParWhenCouponEqualsYieldUnderConsistentConditions` |
| Monotonic in yield | Increasing yield decreases dirty price. | `PricingInvariantTest#increasingYieldDecreasesDirtyPrice` |
| Price-yield-price round trip | Pricing, solving the yield, and repricing stays within solver tolerance. | `PricingInvariantTest#dirtyPriceYieldPriceRoundTripStaysWithinSolverTolerance` |
| Determinism | Repeated pricing calls are deterministic. | `PricingInvariantTest#repeatedPricingCallsAreDeterministic` |
| 1/4/16 thread safety | Pricing is thread-safe across one, four and sixteen threads. | `PricingInvariantTest#pricingIsThreadSafeAcrossOneFourAndSixteenThreads` |
| BigDecimal/double parity | The BigDecimal and double paths agree within the documented tolerance. | `PricingInvariantTest#bigDecimalAndDoublePathsAgreeWithinDocumentedTolerance` |
| Flat curve vs yield price | A flat curve with zero spread matches the reference yield price. | `CurvePricerTest#flatCurveWithZeroSpreadMatchesReferencePrice` |
| Price falls as spread rises | Dirty price strictly decreases as the spread rises. | `CurvePricerTest#dirtyPriceStrictlyDecreasesAsSpreadRises` |
| Z-spread round trip | Solving the Z-spread recovers the spread. | `ZSpreadSolverTest#roundTripRecoversSpread` |
| Schedule dates increase and end at maturity | Generated schedule dates strictly increase and end at the adjusted maturity. | `BondPricingPropertiesTest#generatedScheduleIsStrictlyIncreasingAndEndsAtAdjustedMaturity` |
| Golden vectors | Every QuantLib golden-vector row is matched. | `GoldenVectorTest#matchesEveryGoldenVectorAndCollectsAllMismatches` |

Total tests after adding INV-01..INV-07: 127 (`mvn -B clean test`).
