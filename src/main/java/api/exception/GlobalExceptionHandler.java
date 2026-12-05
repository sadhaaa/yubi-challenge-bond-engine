package api.exception;

import api.dto.ApiErrorResponse;
import core.curve.CurvePricingException;
import core.curve.ZSpreadSolverException;
import core.instrument.BondEngineException;
import core.solver.YieldSolverException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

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

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleMethodNotSupported(HttpRequestMethodNotSupportedException exception) {
        return error(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED", "Request method is not supported for this endpoint");
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException exception) {
        return error(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE", "Request media type is not supported for this endpoint");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNoResourceFound(NoResourceFoundException exception) {
        return error(HttpStatus.NOT_FOUND, "NOT_FOUND", "The requested resource was not found");
    }

    @ExceptionHandler({ArithmeticException.class, NumberFormatException.class})
    public ResponseEntity<ApiErrorResponse> handleNumericRange(RuntimeException exception) {
        return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "numeric value out of supported range");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleUnexpected(Exception exception) {
        LOGGER.error("Unexpected error handling request", exception);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "An unexpected error occurred");
    }

    private static ResponseEntity<ApiErrorResponse> error(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status)
                .body(new ApiErrorResponse("ERROR", code, message, List.of()));
    }
}
