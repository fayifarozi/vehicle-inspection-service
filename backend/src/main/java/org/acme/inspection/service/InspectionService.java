package org.acme.inspection.service;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.acme.inspection.config.ChecklistConfig;
import org.acme.inspection.dto.CreateInspectionRequest;
import org.acme.inspection.dto.FieldErrorItem;
import org.acme.inspection.dto.InspectionItemRequest;
import org.acme.inspection.dto.InspectionItemResponse;
import org.acme.inspection.dto.InspectionListResponse;
import org.acme.inspection.dto.InspectionResponse;
import org.acme.inspection.dto.PageMeta;
import org.acme.inspection.dto.TransitionRequest;
import org.acme.inspection.dto.UpdateInspectionRequest;
import org.acme.inspection.entity.InspectionEntity;
import org.acme.inspection.entity.InspectionItemEntity;
import org.acme.inspection.repository.InspectionRepository;
import org.acme.inspection.repository.VehicleRepository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

@ApplicationScoped
public class InspectionService {
    private static final Set<String> ALLOWED_TRANSITIONS = Set.of(
            "DRAFT->SUBMITTED",
            "SUBMITTED->APPROVED",
            "SUBMITTED->RECHECK",
            "RECHECK->SUBMITTED");

    @Inject
    VehicleRepository vehicleRepository;

    @Inject
    InspectionRepository inspectionRepository;

    @Inject
    ChecklistConfig checklistConfig;

    @Inject
    AuditService auditService;

    @Transactional
    public InspectionResponse createDraft(CreateInspectionRequest req) {
        if (req == null || req.vehicle_id() == null) {
            throw new DomainValidationException("Invalid request", List.of(
                    new FieldErrorItem("vehicle_id", "must not be null")));

        }
        if (vehicleRepository.findById(req.vehicle_id()) == null) {
            throw new ResourceNotFoundException("Vehicle not found");
        }
        if (req.inspector_name() == null || req.inspector_name().isBlank()) {
            throw new DomainValidationException("Invalid request", List.of(
                    new FieldErrorItem("inspector_name", "must not be blank")));
        }
        boolean hasKey = Boolean.TRUE.equals(req.has_key());
        List<InspectionItemRequest> incomingItems = req.items() == null ? List.of() : req.items();

        List<FieldErrorItem> errors = validateItems(hasKey, incomingItems);
        if (!errors.isEmpty()) {
            throw new DomainValidationException("Validation failed", errors);
        }

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        InspectionEntity entity = new InspectionEntity();
        entity.vehicleId = req.vehicle_id();
        entity.inspectorName = req.inspector_name().trim();
        entity.hasKey = hasKey;
        entity.status = "DRAFT";
        entity.version = 1;
        entity.createdAt = now;
        entity.updatedAt = now;

        replaceItems(entity, incomingItems);
        inspectionRepository.persist(entity);
        inspectionRepository.flush();

        auditService.record(
                entity.id,
                "CREATED",
                null,
                entity.status,
                entity.inspectorName,
                now,
                null);

        return toResponse(entity);
    }

    @Transactional
    public InspectionResponse update(Long id, UpdateInspectionRequest req) {
        InspectionEntity entity = findOrThrow(id);

        if ("APPROVED".equals(entity.status)) {
            throw new ConflictException("Approved inspection is final", List.of(
                    new FieldErrorItem("status", "APPROVED inspection cannot be modified")));
        }
        if (!"DRAFT".equals(entity.status) && !"RECHECK".equals(entity.status)) {
            throw new ConflictException("Inspection cannot be modified in current status", List.of(
                    new FieldErrorItem("status", "Only DRAFT or RECHECK can be updated")));
        }
        if (req == null || req.version() == null) {
            throw new DomainValidationException("Invalid request", List.of(
                    new FieldErrorItem("version", "must not be null")));
        }
        if (!req.version().equals(entity.version)) {
            throw new ConflictException("Version conflict", List.of(
                    new FieldErrorItem("version", "Stale version")));
        }
        if (req.inspector_name() == null || req.inspector_name().isBlank()) {
            throw new DomainValidationException("Invalid request", List.of(
                    new FieldErrorItem("inspector_name", "must not be blank")));
        }

        boolean hasKey = Boolean.TRUE.equals(req.has_key());
        List<InspectionItemRequest> incomingItems = req.items() == null ? List.of() : req.items();

        List<FieldErrorItem> errors = validateItems(hasKey, incomingItems);
        if (!errors.isEmpty()) {
            throw new DomainValidationException("Validation failed", errors);
        }

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        String oldStatus = entity.status;
        entity.inspectorName = req.inspector_name().trim();
        entity.hasKey = hasKey;
        entity.version = entity.version + 1;
        entity.updatedAt = now;

        replaceItems(entity, incomingItems);
        inspectionRepository.flush();

        auditService.record(
                entity.id,
                "UPDATED",
                oldStatus,
                entity.status,
                entity.inspectorName,
                now,
                null);

        return toResponse(entity);
    }

    public InspectionResponse getById(Long id) {
        return toResponse(findOrThrow(id));
    }

    public InspectionListResponse list(String status, Long vehicleId, Integer pageParam, Integer limitParam) {
        int page = (pageParam == null || pageParam < 1) ? 1 : pageParam;
        int limit = (limitParam == null || limitParam < 1) ? 10 : Math.min(limitParam, 100);

        InspectionRepository.PagedResult paged = inspectionRepository.search(status, vehicleId, page, limit);
        List<InspectionResponse> items = paged.items().stream().map(this::toResponse).toList();
        return new InspectionListResponse(items, new PageMeta(page, limit, paged.total()));
    }

    @Transactional
    public InspectionResponse transition(Long id, TransitionRequest req) {
        InspectionEntity entity = findOrThrow(id);

        if (req == null || req.to() == null || req.to().isBlank()) {
            throw new DomainValidationException("Invalid transition target", List.of(
                    new FieldErrorItem("to", "must not be blank")));
        }
        if (!Set.of("DRAFT", "SUBMITTED", "APPROVED", "RECHECK").contains(req.to())) {
            throw new DomainValidationException("Unknown target status", List.of(
                    new FieldErrorItem("to", "Unknown status value: " + req.to())));
        }

        String key = entity.status + "->" + req.to();
        if (!ALLOWED_TRANSITIONS.contains(key)) {
            throw new ConflictException("Illegal transition", List.of(
                    new FieldErrorItem("to", entity.status + " cannot move to " + req.to())));
        }

        if ("SUBMITTED".equals(req.to())) {
            List<FieldErrorItem> completenessErrors = validateAll14PointsPresent(entity.items);
            if (!completenessErrors.isEmpty()) {
                throw new DomainValidationException("Incomplete inspection checklist", completenessErrors);
            }
        }

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        String fromStatus = entity.status;
        entity.status = req.to();
        entity.version = entity.version + 1;
        entity.updatedAt = now;
        inspectionRepository.flush();

        String actor = (req.actor() != null && !req.actor().isBlank()) ? req.actor().trim() : "system";
        auditService.record(
                entity.id,
                "TRANSITION",
                fromStatus,
                entity.status,
                actor,
                now,
                req.note());

        return toResponse(entity);
    }

    public List<FieldErrorItem> validateItems(boolean hasKey, List<InspectionItemRequest> items) {
        List<FieldErrorItem> errors = new ArrayList<>();
        Set<String> seenCodes = new HashSet<>();

        for (int i = 0; i < items.size(); i++) {
            InspectionItemRequest item = items.get(i);
            String code = item.point_code();
            ChecklistConfig.ChecklistPoint point = code == null ? null : checklistConfig.findCarPoint(code);

            if (point == null) {
                errors.add(new FieldErrorItem("items[" + i + "].point_code", "Invalid point_code"));
            } else if (!seenCodes.add(code)) {
                errors.add(new FieldErrorItem("items[" + i + "].point_code", "Duplicate point_code"));
            }

            String cond = item.condition();
            if (!checklistConfig.isValidCondition(cond)) {
                errors.add(new FieldErrorItem("items[" + i + "].condition", "Invalid condition"));
                continue;
            }

            if (!hasKey && point != null && "ENGINE".equals(point.section()) && !"NOT_INSPECTABLE".equals(cond)) {
                errors.add(new FieldErrorItem(
                        "items[" + i + "].condition",
                        "ENGINE point must be NOT_INSPECTABLE when has_key is false"));
            }

            if ("NOT_INSPECTABLE".equals(cond) && (item.note() == null || item.note().isBlank())) {
                errors.add(new FieldErrorItem("items[" + i + "].note", "note is required for NOT_INSPECTABLE"));
            }

            if ("MAJOR_DAMAGE".equals(cond)) {
                boolean hasPhoto = item.photo_refs() != null
                        && item.photo_refs().stream().anyMatch(p -> p != null && !p.isBlank());
                if (!hasPhoto) {
                    errors.add(new FieldErrorItem(
                            "items[" + i + "].photo_refs",
                            "At least one photo_ref is required for MAJOR_DAMAGE"));
                }
            }
        }
        return errors;
    }

    public List<FieldErrorItem> validateAll14PointsPresent(List<InspectionItemEntity> items) {
        Set<String> presentCodes = items.stream()
                .map(it -> it.pointCode)
                .collect(java.util.stream.Collectors.toSet());

        List<FieldErrorItem> missingErrors = new ArrayList<>();
        for (String requiredCode : checklistConfig.getAllCarPointCodes()) {
            if (!presentCodes.contains(requiredCode)) {
                missingErrors.add(new FieldErrorItem("items." + requiredCode, "Missing required inspection point"));
            }
        }
        return missingErrors;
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

    private InspectionEntity findOrThrow(Long id) {
        InspectionEntity entity = inspectionRepository.findById(id);
        if (entity == null) {
            throw new ResourceNotFoundException("Inspection not found");
        }
        return entity;
    }

    public InspectionResponse toResponse(InspectionEntity entity) {
        List<InspectionItemResponse> itemDto = entity.items.stream()
                .map(it -> new InspectionItemResponse(
                        it.pointCode,
                        it.condition,
                        it.note,
                        it.photoRefs == null
                                ? List.of()
                                : List.copyOf(it.photoRefs)))
                .toList();

        return new InspectionResponse(entity.id,
                entity.vehicleId,
                entity.clientId == null ? null : entity.clientId.toString(),
                entity.inspectorName,
                entity.hasKey,
                entity.status,
                entity.version,
                entity.createdAt.toString(),
                entity.updatedAt.toString(),
                itemDto);
    }

}
