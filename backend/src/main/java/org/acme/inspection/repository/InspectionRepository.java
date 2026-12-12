package org.acme.inspection.repository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.acme.inspection.entity.InspectionEntity;

import io.quarkus.hibernate.orm.panache.PanacheQuery;
import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import io.quarkus.panache.common.Page;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class InspectionRepository implements PanacheRepositoryBase<InspectionEntity, Long> {
    public Optional<InspectionEntity> findByClientId(UUID clientId) {
        if (clientId == null) {
            return Optional.empty();
        }
        return find("clientId", clientId).firstResultOptional();
    }

    public record PagedResult(List<InspectionEntity> items, long total) {
    }

    public PagedResult search(String status, Long vehicleId, int page, int limit) {
        List<String> clauses = new ArrayList<>();
        Map<String, Object> params = new HashMap<>();

        if (status != null && !status.isBlank()) {
            clauses.add("status = :status");
            params.put("status", status.trim());
        }
        if (vehicleId != null) {
            clauses.add("vehicleId = :vehicleId");
            params.put("vehicleId", vehicleId);
        }

        String query = clauses.isEmpty()
                ? "ORDER BY updatedAt DESC, id DESC"
                : String.join(" AND ", clauses) + " ORDER BY updatedAt DESC, id DESC";

        PanacheQuery<InspectionEntity> panacheQuery = params.isEmpty()
                ? find(query)
                : find(query, params);

        long total = panacheQuery.count();
        List<InspectionEntity> list = panacheQuery.page(Page.of(page - 1, limit)).list();
        return new PagedResult(list, total);
    }
}
