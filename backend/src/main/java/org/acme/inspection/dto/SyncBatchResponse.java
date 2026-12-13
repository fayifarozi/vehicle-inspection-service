package org.acme.inspection.dto;

import java.util.List;

public record SyncBatchResponse(
        List<SyncResultItem> results) {
}
