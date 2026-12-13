package org.acme.inspection.service;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.acme.inspection.dto.FieldErrorItem;
import org.acme.inspection.dto.InspectionItemRequest;
import org.acme.inspection.dto.SyncBatchRequest;
import org.acme.inspection.dto.SyncBatchResponse;
import org.acme.inspection.dto.SyncInspectionItem;
import org.acme.inspection.dto.SyncResultItem;
import org.acme.inspection.entity.InspectionEntity;
import org.acme.inspection.entity.InspectionItemEntity;
import org.acme.inspection.repository.InspectionRepository;
import org.acme.inspection.repository.VehicleRepository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

@ApplicationScoped
public class SyncService {
    private static final Set<String> ALLOWED_SYNC_STATUSES = Set.of("DRAFT", "SUBMITTED");

    @Inject
    InspectionRepository inspectionRepository;

    @Inject
    VehicleRepository vehicleRepository;

    @Inject
    InspectionService inspectionService;

    @Inject
    AuditService auditService;

    public SyncBatchResponse processBatch(SyncBatchRequest req) {
        if (req == null || req.inspections() == null) {
            throw new DomainValidationException("Invalid sync payload", List.of(
                    new FieldErrorItem("inspections", "must not be null")));
        }

        String actor = (req.device_id() != null && !req.device_id().isBlank())
                ? req.device_id().trim()
                : "sync-client";

        List<SyncResultItem> results = new ArrayList<>(req.inspections().size());
        for (SyncInspectionItem item : req.inspections()) {
            results.add(processSingleItem(actor, req.device_id(), item));
        }
        return new SyncBatchResponse(results);
    }

    @Transactional
    protected SyncResultItem processSingleItem(String actor, String deviceId, SyncInspectionItem item) {
        String clientIdStr = item.client_id() == null ? null : item.client_id().toString();

        if (item.client_id() == null) {
            return new SyncResultItem(
                    null,
                    "REJECTED",
                    null,
                    null,
                    null,
                    List.of(new FieldErrorItem("client_id", "must not be null")));
        }

        Optional<InspectionEntity> existingOpt = inspectionRepository.findByClientId(item.client_id());
        if (existingOpt.isEmpty()) {
            List<FieldErrorItem> errors = validateSyncPayload(item, null);
            if (!errors.isEmpty()) {
                return new SyncResultItem(clientIdStr, "REJECTED", null, null, null, errors);
            }

            OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
            InspectionEntity entity = new InspectionEntity();
            entity.clientId = item.client_id();
            entity.vehicleId = item.vehicle_id();
            entity.inspectorName = item.inspector_name().trim();
            entity.hasKey = Boolean.TRUE.equals(item.has_key());
            entity.status = item.status();
            entity.version = 1;
            entity.createdAt = now;
            entity.updatedAt = now;

            replaceItems(entity, item.items() == null ? List.of() : item.items());
            inspectionRepository.persist(entity);
            inspectionRepository.flush();

            auditService.record(
                    entity.id,
                    "SYNC_CREATED",
                    null,
                    entity.status,
                    actor,
                    now,
                    null,
                    deviceId,
                    clientIdStr,
                    entity.version);

            return new SyncResultItem(clientIdStr, "CREATED", entity.id, entity.version, null, List.of());
        }

        InspectionEntity existing = existingOpt.get();
        if (isPayloadIdenticalToServer(existing, item)) {
            return new SyncResultItem(
                    clientIdStr,
                    "DUPLICATE",
                    existing.id,
                    existing.version,
                    null,
                    List.of());
        }

        boolean lockedStatus = "APPROVED".equals(existing.status) || "SUBMITTED".equals(existing.status);
        boolean versionMismatch = !Objects.equals(item.base_version(), existing.version);
        if (lockedStatus || versionMismatch) {
            return new SyncResultItem(
                    clientIdStr,
                    "CONFLICT",
                    existing.id,
                    existing.version,
                    existing.status,
                    List.of());
        }

        List<FieldErrorItem> errors = validateSyncPayload(item, existing);
        if (!errors.isEmpty()) {
            return new SyncResultItem(
                    clientIdStr,
                    "REJECTED",
                    existing.id,
                    existing.version,
                    null,
                    errors);
        }

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        String oldStatus = existing.status;
        existing.vehicleId = item.vehicle_id();
        existing.inspectorName = item.inspector_name().trim();
        existing.hasKey = Boolean.TRUE.equals(item.has_key());
        existing.status = item.status();
        existing.version = existing.version + 1;
        existing.updatedAt = now;

        replaceItems(existing, item.items() == null ? List.of() : item.items());
        inspectionRepository.flush();

        auditService.record(
                existing.id,
                "SYNC_UPDATED",
                oldStatus,
                existing.status,
                actor,
                now,
                null,
                deviceId,
                clientIdStr,
                existing.version);

        return new SyncResultItem(
                clientIdStr,
                "UPDATED",
                existing.id,
                existing.version,
                null,
                List.of());
    }

    private List<FieldErrorItem> validateSyncPayload(SyncInspectionItem item, InspectionEntity existsForUpdate) {
        List<FieldErrorItem> errors = new ArrayList<>();
        if (item.vehicle_id() == null) {
            errors.add(new FieldErrorItem("vehicle_id", "must not be null"));
        } else if (vehicleRepository.findById(item.vehicle_id()) == null) {
            errors.add(new FieldErrorItem("vechicle_id", "Vehicle not found"));
        }
        if (item.inspector_name() == null || item.inspector_name().isBlank()) {
            errors.add(new FieldErrorItem("inspector_name", "must not blank"));
        }
        if (item.status() == null || !ALLOWED_SYNC_STATUSES.contains(item.status())) {
            errors.add(new FieldErrorItem("status", "Sync status must be DRAFT or SUBMITTED"));
        }
        boolean hasKey = Boolean.TRUE.equals(item.has_key());
        List<InspectionItemRequest> incomingItems = item.items() == null ? List.of() : item.items();
        errors.addAll(inspectionService.validateItems(hasKey, incomingItems));

        return errors;
    }

    private boolean isPayloadIdenticalToServer(InspectionEntity server, SyncInspectionItem payload) {
        if (!Objects.equals(server.vehicleId, payload.vehicle_id())) {
            return false;
        }
        String payloadInspector = payload.inspector_name() == null ? null : payload.inspector_name().trim();
        if (!Objects.equals(server.inspectorName, payloadInspector)) {
            return false;
        }
        if (!Objects.equals(server.hasKey, Boolean.TRUE.equals(payload.has_key()))) {
            return false;
        }
        if (!Objects.equals(server.status, payload.status())) {
            return false;
        }

        List<InspectionItemEntity> serverSorted = server.items.stream()
                .sorted(Comparator.comparing(a -> a.pointCode == null ? "" : a.pointCode))
                .toList();
        List<InspectionItemRequest> payloadList = payload.items() == null ? List.of() : payload.items();
        List<InspectionItemRequest> payloadSorted = payloadList.stream()
                .sorted(Comparator.comparing(a -> a.point_code() == null ? "" : a.point_code()))
                .toList();

        if (serverSorted.size() != payloadSorted.size()) {
            return false;
        }
        for (int i = 0; i < serverSorted.size(); i++) {
            InspectionItemEntity s = serverSorted.get(i);
            InspectionItemRequest p = payloadSorted.get(i);
            List<String> sPhotos = s.photoRefs == null ? List.of() : s.photoRefs;
            List<String> pPhotos = p.photo_refs() == null ? List.of() : p.photo_refs();
            if (!Objects.equals(s.pointCode, p.point_code())
                    || !Objects.equals(s.condition, p.condition())
                    || !Objects.equals(s.note, p.note())
                    || !Objects.equals(sPhotos, pPhotos)) {
                return false;
            }
        }
        return true;
    }

    private void replaceItems(InspectionEntity entity, List<InspectionItemRequest> incomingItems) {
        entity.items.clear();
        if (entity.id != null) {
            inspectionRepository.flush();
        }
        for (InspectionItemRequest reqItem : incomingItems) {
            InspectionItemEntity itemEntity = new InspectionItemEntity();
            itemEntity.inspection = entity;
            itemEntity.pointCode = reqItem.point_code();
            itemEntity.condition = reqItem.condition();
            itemEntity.note = reqItem.note();
            itemEntity.photoRefs = reqItem.photo_refs() == null
                    ? new ArrayList<>()
                    : new ArrayList<>(reqItem.photo_refs());
            entity.items.add(itemEntity);
        }
    }
}
