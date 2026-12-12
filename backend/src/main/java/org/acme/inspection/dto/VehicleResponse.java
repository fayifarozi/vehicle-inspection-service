package org.acme.inspection.dto;

public record VehicleResponse(
        Long id,
        String plate_number,
        String type,
        String brand,
        String model,
        Integer year) {
}