package com.yavor.server.exception;

import com.yavor.server.exception.custom.ApiException;
import com.yavor.server.exception.dto.GeneralErrorResponse;
import com.yavor.server.exception.dto.ValidationErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<GeneralErrorResponse> handleApiException(ApiException exception, HttpServletRequest request) {
        HttpStatus status = exception.getStatus();

        if (status.is5xxServerError()) {
            log.error("Request failed with status {}: {}", status.value(), exception.getMessage(), exception);
        } else {
            log.warn("Request failed with status {}: {}", status.value(), exception.getMessage());
        }

        return buildError(status, exception.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<GeneralErrorResponse> handleSecurityAccessDenied(
            AccessDeniedException exception,
            HttpServletRequest request
    ) {
        log.warn("Insufficient permissions: {}", exception.getMessage());
        return buildError(HttpStatus.FORBIDDEN, "You do not have permission to perform this action", request.getRequestURI());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<GeneralErrorResponse> handleGeneric(Exception exception, HttpServletRequest request) {
        log.error("Unexpected server error", exception);
        return buildError(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected server error", request.getRequestURI());
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();

        for (ObjectError error : exception.getBindingResult().getAllErrors()) {
            String field = error instanceof FieldError fieldError ? fieldError.getField() : error.getObjectName();
            fieldErrors.putIfAbsent(field, validationMessage(error));
        }

        return handleValidationErrors(exception, headers, status, request, fieldErrors);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException exception,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request
    ) {
        if (exception.isForReturnValue()) {
            return super.handleHandlerMethodValidationException(exception, headers, status, request);
        }

        Map<String, String> fieldErrors = new LinkedHashMap<>();

        for (ParameterValidationResult result : exception.getParameterValidationResults()) {
            String parameterName = Objects.requireNonNullElse(
                    result.getMethodParameter().getParameterName(),
                    "arg" + result.getMethodParameter().getParameterIndex()
            );

            for (MessageSourceResolvable error : result.getResolvableErrors()) {
                String field = error instanceof FieldError fieldError ? fieldError.getField() : parameterName;
                fieldErrors.putIfAbsent(field, validationMessage(error));
            }
        }

        for (MessageSourceResolvable error : exception.getCrossParameterValidationResults()) {
            fieldErrors.putIfAbsent("request", validationMessage(error));
        }

        return handleValidationErrors(exception, headers, status, request, fieldErrors);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception exception,
            Object body,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request
    ) {
        String message = frameworkErrorMessage(exception, body, status);

        if (status.is5xxServerError()) {
            log.error("Unexpected server error", exception);
        } else {
            log.warn("Request failed with status {}: {}", status.value(), exception.getClass().getSimpleName());
        }

        GeneralErrorResponse response = createErrorResponse(status, message, requestPath(request));
        return super.handleExceptionInternal(exception, response, headers, status, request);
    }

    private ResponseEntity<Object> handleValidationErrors(
            Exception exception,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request,
            Map<String, String> fieldErrors
    ) {
        ValidationErrorResponse response = new ValidationErrorResponse(
                status.value(),
                reasonPhrase(status),
                "Validation failed",
                fieldErrors,
                Instant.now(),
                requestPath(request)
        );

        log.warn("Validation failed for fields: {}", fieldErrors.keySet());
        return super.handleExceptionInternal(exception, response, headers, status, request);
    }

    private String frameworkErrorMessage(Exception exception, Object body, HttpStatusCode status) {
        if (status.is5xxServerError()) {
            return "Unexpected server error";
        }

        if (exception instanceof HttpMessageNotReadableException) {
            return "Malformed JSON request body";
        }

        if (exception instanceof TypeMismatchException) {
            return "Invalid request parameter";
        }

        if (body instanceof ProblemDetail problemDetail && problemDetail.getDetail() != null) {
            return problemDetail.getDetail();
        }

        if (exception instanceof ErrorResponse errorResponse && errorResponse.getBody().getDetail() != null) {
            return errorResponse.getBody().getDetail();
        }

        return reasonPhrase(status);
    }

    private ResponseEntity<GeneralErrorResponse> buildError(HttpStatus status, String message, String path) {
        GeneralErrorResponse response = createErrorResponse(status, message, path);
        return ResponseEntity.status(status).body(response);
    }

    private GeneralErrorResponse createErrorResponse(HttpStatusCode status, String message, String path) {
        return new GeneralErrorResponse(
                status.value(),
                reasonPhrase(status),
                message,
                Instant.now(),
                path
        );
    }

    private String reasonPhrase(HttpStatusCode status) {
        HttpStatus httpStatus = HttpStatus.resolve(status.value());
        return httpStatus != null ? httpStatus.getReasonPhrase() : "HTTP " + status.value();
    }

    private String requestPath(WebRequest request) {
        ServletWebRequest servletWebRequest = (ServletWebRequest) request;
        return servletWebRequest.getRequest().getRequestURI();
    }

    private String validationMessage(MessageSourceResolvable error) {
        return Objects.requireNonNullElse(error.getDefaultMessage(), "Invalid value");
    }
}
