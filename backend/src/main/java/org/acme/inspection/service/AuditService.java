package org.acme.inspection.service;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import com.mongodb.client.model.Sorts;
import io.quarkus.runtime.Startup;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.acme.inspection.dto.AuditLogResponse;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.eclipse.microprofile.config.inject.ConfigProperty;

@Startup
@ApplicationScoped
public class AuditService {

    @Inject
    MongoClient mongoClient;

    @ConfigProperty(name = "quarkus.mongodb.database", defaultValue = "inspection_audit")
    String databaseName;

    private MongoCollection<Document> collection() {
        return mongoClient.getDatabase(databaseName).getCollection("audit_logs");
    }

    @PostConstruct
    void ensureIndex() {
        collection().createIndex(
                Indexes.ascending("inspection_id", "at"),
                new IndexOptions().background(true));
    }

    public void record(
            Long inspectionId,
            String action,
            String fromStatus,
            String toStatus,
            String actor,
            OffsetDateTime at,
            String note) {
        record(inspectionId, action, fromStatus, toStatus, actor, at, note, null, null, null);
    }

    public void record(
            Long inspectionId,
            String action,
            String fromStatus,
            String toStatus,
            String actor,
            OffsetDateTime at,
            String note,
            String deviceId,
            String clientId,
            Integer version) {
        Map<String, Object> meta = new LinkedHashMap<>();
        if (note != null && !note.isBlank()) {
            meta.put("note", note);
        }
        if (deviceId != null && !deviceId.isBlank()) {
            meta.put("device_id", deviceId);
        }
        if (clientId != null && !clientId.isBlank()) {
            meta.put("client_id", clientId);
        }
        if (version != null) {
            meta.put("version", version);
        }

        Instant timestamp = at == null ? Instant.now() : at.toInstant();
        Document doc = new Document()
                .append("inspection_id", inspectionId)
                .append("action", action)
                .append("from_status", fromStatus)
                .append("to_status", toStatus)
                .append("actor", actor)
                .append("at", timestamp.toString())
                .append("at_epoch_millis", timestamp.toEpochMilli())
                .append("meta", meta);

        collection().insertOne(doc);
    }

    public List<AuditLogResponse> listByInspectionId(Long inspectionId) {
        List<AuditLogResponse> result = new ArrayList<>();
        collection()
                .find(new Document("inspection_id", inspectionId))
                .sort(Sorts.orderBy(Sorts.ascending("at_epoch_millis"), Sorts.ascending("_id")))
                .forEach(doc -> {
                    ObjectId oid = doc.getObjectId("_id");
                    @SuppressWarnings("unchecked")
                    Map<String, Object> meta = doc.get("meta", Map.class);
                    result.add(new AuditLogResponse(
                            oid == null ? null : oid.toHexString(),
                            doc.getLong("inspection_id"),
                            doc.getString("action"),
                            doc.getString("from_status"),
                            doc.getString("to_status"),
                            doc.getString("actor"),
                            doc.getString("at"),
                            meta == null ? Map.of() : meta));
                });
        return result;
    }
}
