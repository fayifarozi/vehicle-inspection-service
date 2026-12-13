package org.acme.inspection.dto;

import java.util.Map;

public record AuditLogResponse(
        String id,
        Long inspection_id,
        String action,
        String from_status,
        String to_status,
        String actor,
        String at,
        Map<String, Object> meta) {
}
