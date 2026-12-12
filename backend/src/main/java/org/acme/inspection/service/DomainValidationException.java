package org.acme.inspection.service;

import java.util.List;

import org.acme.inspection.dto.FieldErrorItem;

public class DomainValidationException extends RuntimeException {
    private final List<FieldErrorItem> errors;

    public DomainValidationException(String message, List<FieldErrorItem> errors) {
        super(message);
        this.errors = errors;
    }

    public List<FieldErrorItem> getErrors() {
        return errors;
    }
}
