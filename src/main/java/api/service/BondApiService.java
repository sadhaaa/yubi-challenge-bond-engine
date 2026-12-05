package api.service;

import api.dto.BatchPriceResponse;
import api.dto.CurvePriceRequest;
import api.dto.CurvePriceResponse;
import api.dto.ElasticityRequest;
import api.dto.ElasticityResponse;
import api.dto.PriceRequest;
import api.dto.PriceResponse;
import api.dto.RiskResponse;
import api.dto.YieldRequest;
import api.dto.YieldResponse;
import api.dto.ZSpreadRequest;
import api.dto.ZSpreadResponse;
import api.exception.ApiRequestException;
import core.calculation.DoubleCalculationPath;
import core.curve.CurvePricer;
import core.curve.ZSpreadSolveResult;
import core.curve.ZSpreadSolver;
import core.curve.ZeroCurve;
import core.elasticity.PriceElasticity;
import core.elasticity.PriceElasticityResult;
import core.instrument.Bond;
import core.pricing.AccruedInterestCalculator;
import core.pricing.BondPriceResult;
import core.pricing.BondPricer;
import core.pricing.PriceConversions;
import core.risk.BondRiskMeasures;
import core.risk.BondRiskResult;
import core.solver.PriceBasis;
import core.solver.YieldSolveResult;
import core.solver.YieldSolver;
import core.solver.YieldSolverConfig;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadPoolExecutor;
import org.springframework.stereotype.Service;

@Service
public class BondApiService {
    private final BondRequestMapper mapper;
    private final ThreadPoolExecutor batchExecutor;

    public BondApiService(BondRequestMapper mapper, ThreadPoolExecutor batchExecutor) {
        this.mapper = mapper;
        this.batchExecutor = batchExecutor;
    }

    public PriceResponse price(PriceRequest request) {
        return price(request, CalcMode.REFERENCE);
    }

    public PriceResponse price(PriceRequest request, CalcMode mode) {
        if (request == null || request.yield() == null) throw new ApiRequestException("yield is required");
        Bond bond = mapper.toBond(request.bond());
        if (mode == CalcMode.FAST) {
            DoubleCalculationPath path = new DoubleCalculationPath();
            double dirty = path.dirtyPrice(bond, request.yield().doubleValue());
            double accruedValue = path.accruedInterest(bond);
            double cleanValue = path.cleanPrice(bond, dirty);
            return new PriceResponse("SUCCESS", BigDecimal.valueOf(dirty),
                    BigDecimal.valueOf(cleanValue), BigDecimal.valueOf(accruedValue));
        }
        BondPriceResult result = BondPricer.price(bond, request.yield());
        BigDecimal accrued = AccruedInterestCalculator.accruedInterest(bond);
        BigDecimal clean = PriceConversions.cleanPrice(bond, result.dirtyPrice());
        return new PriceResponse("SUCCESS", result.dirtyPrice(), clean, accrued);
    }

    public BatchPriceResponse priceBatch(List<PriceRequest> requests) {
        return priceBatch(requests, CalcMode.REFERENCE);
    }

    public BatchPriceResponse priceBatch(List<PriceRequest> requests, CalcMode mode) {
        if (requests == null) throw new ApiRequestException("items is required");
        List<CompletableFuture<BatchPriceResponse.Item>> futures = new ArrayList<>();
        for (int index = 0; index < requests.size(); index++) {
            int itemIndex = index;
            PriceRequest request = requests.get(index);
            futures.add(CompletableFuture.supplyAsync(() -> priceItem(itemIndex, request, mode), batchExecutor));
        }
        List<BatchPriceResponse.Item> items = futures.stream().map(CompletableFuture::join).toList();
        boolean success = items.stream().allMatch(item -> "SUCCESS".equals(item.status()));
        return new BatchPriceResponse(success ? "SUCCESS" : "PARTIAL_FAILURE", items);
    }

    private BatchPriceResponse.Item priceItem(int index, PriceRequest request, CalcMode mode) {
        try {
            PriceResponse response = price(request, mode);
            return new BatchPriceResponse.Item(index, response.status(), response.dirtyPrice(),
                    response.cleanPrice(), response.accruedInterest(), null);
        } catch (RuntimeException exception) {
            return new BatchPriceResponse.Item(index, "ERROR", null, null, null, exception.getMessage());
        }
    }

    public YieldResponse solveYield(YieldRequest request) {
        if (request == null || request.price() == null || request.basis() == null) {
            throw new ApiRequestException("price and basis are required");
        }
        Bond bond = mapper.toBond(request.bond());
        YieldSolveResult result = YieldSolver.solve(bond, request.price(), request.basis(),
                YieldSolverConfig.defaults(bond.frequency().periodsPerYear()));
        return new YieldResponse("SUCCESS", result.yield(), result.method().name(), result.iterations());
    }

    public RiskResponse risk(api.dto.RiskRequest request) {
        if (request == null || request.yield() == null) throw new ApiRequestException("yield is required");
        BondRiskResult result = BondRiskMeasures.calculate(mapper.toBond(request.bond()), request.yield());
        return new RiskResponse("SUCCESS", result.macaulayDuration(), result.modifiedDuration(),
                result.convexity(), result.dv01());
    }

    public ElasticityResponse elasticity(ElasticityRequest request) {
        if (request == null) throw new ApiRequestException("request body is required");
        PriceElasticityResult result = PriceElasticity.fit(request.prices(), request.quantities());
        return new ElasticityResponse("SUCCESS", result.alpha(), result.beta(), result.rSquared(), result.observationCount());
    }

    public CurvePriceResponse curvePrice(CurvePriceRequest request) {
        if (request == null) throw new ApiRequestException("request body is required");
        Bond bond = mapper.toBond(request.bond());
        ZeroCurve curve = mapper.toCurve(request.curve());
        BigDecimal spread = request.spread() == null ? BigDecimal.ZERO : request.spread();
        CurvePricer.Result result = CurvePricer.price(bond, curve, spread);
        return new CurvePriceResponse("SUCCESS", result.dirtyPrice(), result.cleanPrice(),
                result.accruedInterest(), result.extrapolated());
    }

    public ZSpreadResponse solveZSpread(ZSpreadRequest request) {
        if (request == null || request.price() == null || request.basis() == null) {
            throw new ApiRequestException("price and basis are required");
        }
        Bond bond = mapper.toBond(request.bond());
        ZeroCurve curve = mapper.toCurve(request.curve());
        BigDecimal target = request.basis() == PriceBasis.CLEAN
                ? PriceConversions.dirtyPrice(bond, request.price())
                : request.price();
        ZSpreadSolveResult result = ZSpreadSolver.solve(bond, curve, target);
        return new ZSpreadResponse("SUCCESS", result.zSpread(), result.method().name(), result.iterations());
    }
}
