package org.acme.inspection.resource;

import java.util.List;

import org.acme.inspection.dto.ApiResponse;
import org.acme.inspection.dto.VehicleResponse;
import org.acme.inspection.service.VehicleService;

import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;

@Path("api/v1/vehicles")
public class VehicleResource {

    @Inject
    VehicleService vehicleService;

    @GET
    public ApiResponse<List<VehicleResponse>> listVehicles() {
        return ApiResponse.ok("Vehicles retrieved successfully", vehicleService.getAllVehicles());
    }
}