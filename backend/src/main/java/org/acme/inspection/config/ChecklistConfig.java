package org.acme.inspection.config;

import io.quarkus.runtime.Startup;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Startup
@ApplicationScoped
public class ChecklistConfig {

    public record ChecklistPoint(String point_code, String section, String label) {
    }

    public record ChecklistData(
            int version,
            String note,
            List<String> sections,
            List<String> conditions,
            Map<String, List<ChecklistPoint>> vehicle_types) {
    }

    @Inject
    ObjectMapper objectMapper;

    private List<ChecklistPoint> carPoints = List.of();
    private Map<String, ChecklistPoint> pointByCode = Map.of();
    private Set<String> validConditions = Set.of();

    @PostConstruct
    void init() {
        try (InputStream is = getClass().getClassLoader().getResourceAsStream("checklist.json")) {
            if (is == null) {
                throw new IllegalStateException("checklist.json not found on classpath");
            }
            ChecklistData data = objectMapper.readValue(is, ChecklistData.class);
            List<ChecklistPoint> points = data.vehicle_types().getOrDefault("CAR", List.of());
            this.carPoints = List.copyOf(points);

            Map<String, ChecklistPoint> map = new LinkedHashMap<>();
            for (ChecklistPoint p : points) {
                map.put(p.point_code(), p);
            }
            this.pointByCode = Collections.unmodifiableMap(map);
            this.validConditions = Set.copyOf(data.conditions());
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load checklist.json", e);
        }
    }

    public List<ChecklistPoint> getCarPoints() {
        return carPoints;
    }

    public ChecklistPoint findCarPoint(String pointCode) {
        return pointByCode.get(pointCode);
    }

    public boolean isValidCondition(String condition) {
        return condition != null && validConditions.contains(condition);
    }

    public Set<String> getAllCarPointCodes() {
        return pointByCode.keySet();
    }

    public Set<String> getEnginePointCodes() {
        return carPoints.stream()
                .filter(p -> "ENGINE".equals(p.section()))
                .map(ChecklistPoint::point_code)
                .collect(Collectors.toSet());
    }
}
