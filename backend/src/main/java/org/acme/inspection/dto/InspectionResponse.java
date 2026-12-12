package org.acme.inspection.dto;

import java.util.List;

public record InspectionResponse(
        Long id,
        Long vehicle_id,
        String client_id,
        String inspector_name,
        Boolean has_key,
        String status,
        Integer version,
        String created_at,
        String updated_at,
        List<InspectionItemResponse> items) {
}