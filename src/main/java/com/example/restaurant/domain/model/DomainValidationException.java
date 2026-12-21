package com.example.restaurant.domain.model;

/** Pure domain exception: zero framework dependencies. */
public class DomainValidationException extends RuntimeException {

    public DomainValidationException(String message) {
        super(message);
    }
}
