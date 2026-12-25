package com.ride.hailing.platform.trip.adapter.inbound.web;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import com.ride.hailing.platform.trip.domain.exception.InvalidTripStateException;
import com.ride.hailing.platform.trip.domain.exception.TripNotFoundException;

import jakarta.servlet.http.HttpServletRequest;

@RestControllerAdvice(basePackageClasses = TripController.class)
public class TripExceptionHandler {

    @ExceptionHandler(TripNotFoundException.class)
    public ProblemDetail handleNotFound(TripNotFoundException ex, HttpServletRequest request) {
        return problem(HttpStatus.NOT_FOUND, "Trip Not Found", ex.getMessage(), request);
    }

    @ExceptionHandler(InvalidTripStateException.class)
    public ProblemDetail handleConflict(InvalidTripStateException ex, HttpServletRequest request) {
        return problem(HttpStatus.CONFLICT, "Invalid Trip State", ex.getMessage(), request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage());
        }

        ProblemDetail problemDetail = problem(HttpStatus.BAD_REQUEST, "Validation Failed",
                "One or more request fields are invalid", request);
        problemDetail.setProperty("errors", fieldErrors);
        return problemDetail;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleIllegalArgument(IllegalArgumentException ex, HttpServletRequest request) {
        return problem(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage(), request);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        String message = "Invalid value '" + ex.getValue() + "' for parameter '" + ex.getName() + "'";
        return problem(HttpStatus.BAD_REQUEST, "Invalid Parameter", message, request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleUnreadable(HttpMessageNotReadableException ex, 
                                        HttpServletRequest request) {
        return problem(HttpStatus.BAD_REQUEST, "Malformed Request",
            "Request body is missing or malformed", request);
    }

    private ProblemDetail problem(HttpStatus status, String title, 
                                String detail,HttpServletRequest request) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(status, detail);
        problemDetail.setTitle(title);
        problemDetail.setInstance(URI.create(request.getRequestURI()));
        return problemDetail;
    }
}