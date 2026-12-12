package org.acme.inspection.dto;

public record FieldErrorItem(
                String field,
                String reason) {
}