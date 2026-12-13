package org.acme.inspection.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record SyncResultItem(
        String client_id,
        String result,
        Long inspection_id,
        Integer server_version,
        String server_status,
        List<FieldErrorItem> errors) {
}