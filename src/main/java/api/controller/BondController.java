package api.controller;

import api.dto.BatchPriceRequest;
import api.dto.BatchPriceResponse;
import api.dto.CurvePriceRequest;
import api.dto.CurvePriceResponse;
import api.dto.ElasticityRequest;
import api.dto.ElasticityResponse;
import api.dto.PriceRequest;
import api.dto.PriceResponse;
import api.dto.RiskRequest;
import api.dto.RiskResponse;
import api.dto.YieldRequest;
import api.dto.YieldResponse;
import api.dto.ZSpreadRequest;
import api.dto.ZSpreadResponse;
import api.service.BondApiService;
import api.service.CalcMode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping
public class BondController {
    private final BondApiService service;

    public BondController(BondApiService service) { this.service = service; }

    @PostMapping("/price")
    public ResponseEntity<PriceResponse> price(@RequestBody PriceRequest request,
            @RequestParam(name = "mode", required = false) String mode) {
        CalcMode calcMode = CalcMode.from(mode);
        PriceResponse response = service.price(request, calcMode);
        return ResponseEntity.ok().header("X-Calc-Mode", calcMode.label()).body(response);
    }

    @PostMapping("/price/batch")
    public ResponseEntity<BatchPriceResponse> priceBatch(@RequestBody BatchPriceRequest request,
            @RequestParam(name = "mode", required = false) String mode) {
        CalcMode calcMode = CalcMode.from(mode);
        BatchPriceResponse response = service.priceBatch(request == null ? null : request.items(), calcMode);
        return ResponseEntity.ok().header("X-Calc-Mode", calcMode.label()).body(response);
    }

    @PostMapping("/yield")
    public YieldResponse yield(@RequestBody YieldRequest request) { return service.solveYield(request); }

    @PostMapping("/risk")
    public RiskResponse risk(@RequestBody RiskRequest request) { return service.risk(request); }

    @PostMapping("/elasticity")
    public ElasticityResponse elasticity(@RequestBody ElasticityRequest request) { return service.elasticity(request); }

    @PostMapping("/curve/price")
    public CurvePriceResponse curvePrice(@RequestBody CurvePriceRequest request) { return service.curvePrice(request); }

    @PostMapping("/spread/z")
    public ZSpreadResponse zSpread(@RequestBody ZSpreadRequest request) { return service.solveZSpread(request); }
}
