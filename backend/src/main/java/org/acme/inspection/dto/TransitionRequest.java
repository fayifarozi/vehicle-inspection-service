package org.acme.inspection.dto;

public record TransitionRequest(
        String to,
        String actor,
        String note) {
}