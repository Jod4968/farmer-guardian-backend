package com.farmerguardian.controller;

import java.time.Instant;

import com.farmerguardian.controller.RiskController.BadRequestException;
import com.farmerguardian.service.CropAnalysisService.InvalidUploadException;
import com.farmerguardian.service.WeatherService.WeatherUnavailableException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

/**
 * Every failure leaves the API as JSON with a human-readable `message`, so the
 * dashboard can surface something a farmer can act on rather than a stack trace.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    public record ApiError(int status, String message, String timestamp) {
    }

    @ExceptionHandler({
            BadRequestException.class,
            InvalidUploadException.class,
            HttpMessageNotReadableException.class,
            MissingServletRequestParameterException.class,
            MissingServletRequestPartException.class
    })
    public ResponseEntity<ApiError> handleBadRequest(Exception ex) {
        String message = switch (ex) {
            case HttpMessageNotReadableException _ -> "Request body could not be parsed as JSON.";
            case MissingServletRequestPartException _ ->
                    "Please attach a leaf image in the 'image' field before running the analysis.";
            default -> ex.getMessage();
        };
        return build(HttpStatus.BAD_REQUEST, message);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiError> handleTooLarge(MaxUploadSizeExceededException ex) {
        return build(HttpStatus.CONTENT_TOO_LARGE, "Image is too large. Please upload a photo under 8 MB.");
    }

    @ExceptionHandler(WeatherUnavailableException.class)
    public ResponseEntity<ApiError> handleWeatherDown(WeatherUnavailableException ex) {
        return build(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception ex) {
        log.error("Unhandled error", ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong while running the scan.");
    }

    private ResponseEntity<ApiError> build(HttpStatus status, String message) {
        return ResponseEntity.status(status)
                .body(new ApiError(status.value(), message, Instant.now().toString()));
    }
}
