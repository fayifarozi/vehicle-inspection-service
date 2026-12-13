package org.acme.inspection.dto;

import java.util.List;

public record InspectionItemResponse(
                String point_code,
                String condition,
                String note,
                List<String> photo_refs) {
}
