package org.acme.inspection.dto;

public record PageMeta(
        int page,
        int limit,
        long total) {
}
