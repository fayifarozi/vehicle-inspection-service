package org.acme.inspection.dto;

import java.util.List;

public record SyncBatchRequest(
        String device_id,
        List<SyncInspectionItem> inspections) {
}