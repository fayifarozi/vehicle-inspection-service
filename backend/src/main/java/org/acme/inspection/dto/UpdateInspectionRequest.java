package org.acme.inspection.dto;

import java.util.List;

public record UpdateInspectionRequest(
        Integer version,
        String inspector_name,
        Boolean has_key,
        List<InspectionItemRequest> items) {
}