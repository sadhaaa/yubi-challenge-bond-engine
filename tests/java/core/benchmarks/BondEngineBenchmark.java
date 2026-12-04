package core.benchmarks;

import core.calculation.BigDecimalCalculationPath;
import core.calculation.DoubleCalculationPath;
import core.instrument.Bond;
import core.instrument.BusinessDayConvention;
import core.instrument.CouponFrequency;
import core.instrument.FixedRateBond;
import core.instrument.StubConvention;
import core.schedule.CouponSchedule;
import core.schedule.ScheduleGenerator;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OperationsPerInvocation;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Fork;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * JMH measurements for core bond pricing, list batch pricing, and coupon schedule generation.
 * Run with JMH modes {@code thrpt}, {@code avgt}, and {@code sample} to collect throughput,
 * average latency, and sampled latency percentiles. Batch operations process 64 bonds each.
 */
@State(Scope.Thread)
@BenchmarkMode({Mode.Throughput, Mode.AverageTime, Mode.SampleTime})
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 1, time = 1)
@Measurement(iterations = 2, time = 1)
@Fork(1)
public class BondEngineBenchmark {

    private static final int BATCH_SIZE = 64;
    private static final double YIELD = 0.045;
    private static final BigDecimal COUPON_RATE = new BigDecimal("0.04");
    private static final LocalDate ISSUE_DATE = LocalDate.of(2026, 1, 1);
    private final BigDecimalCalculationPath bigDecimalPath = new BigDecimalCalculationPath();
    private final DoubleCalculationPath doublePath = new DoubleCalculationPath();
    private final ConcurrentHashMap<ScheduleKey, CouponSchedule> scheduleCache = new ConcurrentHashMap<>();
    private Bond singleBond;
    private List<Bond> bondBatch;
    private ScheduleKey scheduleKey;

    /**
     * Creates one representative bond, a fixed 64-bond batch, and a populated schedule cache.
     */
    @Setup(Level.Trial)
    public void setUpBenchmarkData() {
        this.singleBond = createBond(10);
        List<Bond> bonds = new ArrayList<>(BATCH_SIZE);
        for (int index = 0; index < BATCH_SIZE; index++) {
            bonds.add(createBond(4 + index % 16));
        }
        this.bondBatch = List.copyOf(bonds);
        this.scheduleKey = keyFor(singleBond);
        this.scheduleCache.computeIfAbsent(scheduleKey, ignored -> ScheduleGenerator.generate(singleBond));
    }

    /** Measures one BigDecimal reference-path dirty-price calculation. */
    @Benchmark
    public double priceOneBondBigDecimal() {
        return bigDecimalPath.dirtyPrice(singleBond, YIELD);
    }

    /** Measures one double fast-path dirty-price calculation. */
    @Benchmark
    public double priceOneBondDouble() {
        return doublePath.dirtyPrice(singleBond, YIELD);
    }

    /** Measures 64 BigDecimal reference-path prices, reported as bonds per second. */
    @Benchmark
    @OperationsPerInvocation(BATCH_SIZE)
    public double priceBatchBigDecimal() {
        double checksum = 0.0;
        for (Bond bond : bondBatch) {
            checksum += bigDecimalPath.dirtyPrice(bond, YIELD);
        }
        return checksum;
    }

    /** Measures 64 double fast-path prices, reported as bonds per second. */
    @Benchmark
    @OperationsPerInvocation(BATCH_SIZE)
    public double priceBatchDouble() {
        double checksum = 0.0;
        for (Bond bond : bondBatch) {
            checksum += doublePath.dirtyPrice(bond, YIELD);
        }
        return checksum;
    }

    /** Measures schedule generation without caching for the representative bond. */
    @Benchmark
    public CouponSchedule generateScheduleWithoutCache() {
        return ScheduleGenerator.generate(singleBond);
    }

    /** Measures retrieval of a schedule from the benchmark-only concurrent cache. */
    @Benchmark
    public CouponSchedule generateScheduleFromCache() {
        return scheduleCache.computeIfAbsent(scheduleKey, ignored -> ScheduleGenerator.generate(singleBond));
    }

    private static Bond createBond(int maturityYears) {
        return new FixedRateBond(
                new BigDecimal("100"),
                COUPON_RATE,
                CouponFrequency.ANNUAL,
                ISSUE_DATE,
                ISSUE_DATE.plusYears(maturityYears),
                ISSUE_DATE,
                "ACT/365F",
                BusinessDayConvention.UNADJUSTED,
                "WEEKEND_ONLY",
                false,
                StubConvention.SHORT_FIRST);
    }

    private static ScheduleKey keyFor(Bond bond) {
        return new ScheduleKey(
                bond.issueDate(),
                bond.maturityDate(),
                bond.frequency(),
                bond.businessDayConvention(),
                bond.calendarReference(),
                bond.endOfMonth(),
                bond.stubConvention());
    }

    private record ScheduleKey(
            LocalDate issueDate,
            LocalDate maturityDate,
            CouponFrequency frequency,
            BusinessDayConvention businessDayConvention,
            String calendarReference,
            boolean endOfMonth,
            StubConvention stubConvention) {
    }
}
