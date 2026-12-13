package org.acme.inspection.dto;

import java.util.List;
import java.util.UUID;

public record SyncInspectionItem(
        UUID client_id,
        Integer base_version,
        Long vehicle_id,
        String inspector_name,
        Boolean has_key,
        String status,
        List<InspectionItemRequest> items) {
}
