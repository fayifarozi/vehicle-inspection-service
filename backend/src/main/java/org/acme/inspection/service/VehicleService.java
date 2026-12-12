package org.acme.inspection.service;

import org.acme.inspection.dto.VehicleResponse;
import org.acme.inspection.repository.VehicleRepository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.List;

@ApplicationScoped
public class VehicleService {

    @Inject
    VehicleRepository vehicleRepository;

    public List<VehicleResponse> getAllVehicles() {
        return vehicleRepository.listAllOrderedById().stream()
                .map(v -> new VehicleResponse(
                        v.id,
                        v.plateNumber,
                        v.type,
                        v.brand,
                        v.model,
                        v.year))
                .toList();
    }
}