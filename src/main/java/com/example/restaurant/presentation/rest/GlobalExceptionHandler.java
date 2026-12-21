package com.example.restaurant.presentation.rest;

import com.example.restaurant.application.FavoriteReviewNotFoundException;
import com.example.restaurant.domain.model.AppLanguage;
import com.example.restaurant.domain.model.DomainValidationException;
import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientException;
import org.springframework.web.context.request.WebRequest;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private final MessageSource messageSource;

    public GlobalExceptionHandler(MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    @ExceptionHandler(FavoriteReviewNotFoundException.class)
    public ProblemDetail handleFavoriteNotFound(
            FavoriteReviewNotFoundException ex, WebRequest request) {
        Locale locale = resolveLocale(request);
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.NOT_FOUND);
        problem.setTitle(
                messageSource.getMessage(
                        "error.not_found.title", null, "Favorite Review Not Found", locale));
        problem.setDetail(ex.getMessage());
        return problem;
    }

    @ExceptionHandler(DomainValidationException.class)
    public ProblemDetail handleDomainValidation(DomainValidationException ex, WebRequest request) {
        Locale locale = resolveLocale(request);
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        problem.setTitle(
                messageSource.getMessage(
                        "error.domain.title", null, "Domain Rule Violation", locale));
        problem.setDetail(ex.getMessage());
        return problem;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex, WebRequest request) {
        Locale locale = resolveLocale(request);
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        problem.setTitle(
                messageSource.getMessage(
                        "error.validation.title", null, "Request Validation Failed", locale));
        problem.setDetail(
                messageSource.getMessage(
                        "error.validation.detail",
                        null,
                        "One or more request fields failed validation constraints.",
                        locale));
        return problem;
    }

    @ExceptionHandler(RestClientException.class)
    public ProblemDetail handleUpstreamApiError(RestClientException ex) {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.BAD_GATEWAY);
        problem.setTitle("External Maps API Error");
        problem.setDetail(ex.getMessage());
        return problem;
    }

    private static Locale resolveLocale(WebRequest request) {
        String langParam = request.getParameter("lang");
        String acceptLang = request.getHeader(HttpHeaders.ACCEPT_LANGUAGE);
        String explicit = (langParam != null && !langParam.isBlank()) ? langParam : acceptLang;
        return AppLanguage.fromCodeOrDetect(explicit, null).toLocale();
    }
}
