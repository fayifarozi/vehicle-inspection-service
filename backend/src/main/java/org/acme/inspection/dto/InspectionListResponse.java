package org.acme.inspection.dto;

import java.util.List;

public record InspectionListResponse(
        List<InspectionResponse> items,
        PageMeta meta) {
}