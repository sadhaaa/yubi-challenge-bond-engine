package api.exception;

import api.dto.ApiErrorResponse;
import core.curve.CurvePricingException;
import core.curve.ZSpreadSolverException;
import core.instrument.BondEngineException;
import core.solver.YieldSolverException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(ApiRequestException.class)
    public ResponseEntity<ApiErrorResponse> handleRequest(ApiRequestException exception) {
        return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", exception.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleUnreadable(HttpMessageNotReadableException exception) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "Request body is missing or contains invalid values");
    }

    @ExceptionHandler(YieldSolverException.class)
    public ResponseEntity<ApiErrorResponse> handleSolver(YieldSolverException exception) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, "YIELD_SOLVER_ERROR", exception.getMessage());
    }

    @ExceptionHandler(ZSpreadSolverException.class)
    public ResponseEntity<ApiErrorResponse> handleZSpreadSolver(ZSpreadSolverException exception) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, "ZSPREAD_SOLVER_ERROR", exception.getMessage());
    }

    @ExceptionHandler(CurvePricingException.class)
    public ResponseEntity<ApiErrorResponse> handleCurvePricing(CurvePricingException exception) {
        return error(HttpStatus.UNPROCESSABLE_ENTITY, "CURVE_PRICING_ERROR", exception.getMessage());
    }

    @ExceptionHandler(BondEngineException.class)
    public ResponseEntity<ApiErrorResponse> handleDomain(BondEngineException exception) {
        return error(HttpStatus.BAD_REQUEST, "BOND_VALIDATION_ERROR", exception.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorResponse> handleIllegalArgument(IllegalArgumentException exception) {
        return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", exception.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleUnexpected(Exception exception) {
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "An unexpected error occurred");
    }

    private static ResponseEntity<ApiErrorResponse> error(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status)
                .body(new ApiErrorResponse("ERROR", code, message, List.of()));
    }
}
