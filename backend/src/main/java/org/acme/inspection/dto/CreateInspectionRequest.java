package org.acme.inspection.dto;

import java.util.List;

public record CreateInspectionRequest(
        Long vehicle_id,
        String inspector_name,
        Boolean has_key,
        List<InspectionItemRequest> items) {
}
