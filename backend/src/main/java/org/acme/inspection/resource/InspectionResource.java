package org.acme.inspection.resource;

import org.acme.inspection.dto.ApiResponse;
import org.acme.inspection.dto.CreateInspectionRequest;
import org.acme.inspection.dto.InspectionListResponse;
import org.acme.inspection.dto.InspectionResponse;
import org.acme.inspection.dto.SyncBatchRequest;
import org.acme.inspection.dto.SyncBatchResponse;
import org.acme.inspection.dto.TransitionRequest;
import org.acme.inspection.dto.UpdateInspectionRequest;
import org.acme.inspection.service.InspectionService;
import org.acme.inspection.service.SyncService;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Path("/api/v1/inspections")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class InspectionResource {

    @Inject
    InspectionService inspectionService;

    @POST
    public Response create(CreateInspectionRequest req) {
        InspectionResponse created = inspectionService.createDraft(req);
        return Response.status(Response.Status.CREATED)
                .entity(ApiResponse.ok("Inspection created successfully", created))
                .build();
    }

    @PUT
    @Path("/{id}")
    public Response update(@PathParam("id") Long id, UpdateInspectionRequest req) {
        InspectionResponse updated = inspectionService.update(id, req);
        return Response.ok(ApiResponse.ok("Inspection updated successfully", updated)).build();
    }

    @GET
    @Path("/{id}")
    public Response getById(@PathParam("id") Long id) {
        InspectionResponse detail = inspectionService.getById(id);
        return Response.ok(ApiResponse.ok("Inspection retrieved successfully", detail)).build();
    }

    @GET
    public Response list(
            @QueryParam("status") String status,
            @QueryParam("vehicle_id") Long vehicleId,
            @QueryParam("page") Integer page,
            @QueryParam("limit") Integer limit) {
        InspectionListResponse result = inspectionService.list(status, vehicleId, page, limit);
        return Response.ok(ApiResponse.ok("Inspection retrieved successfully", result)).build();
    }

    @POST
    @Path("/{id}/transition")
    public Response transition(@PathParam("id") Long id, TransitionRequest req) {
        InspectionResponse updated = inspectionService.transition(id, req);
        return Response.ok(ApiResponse.ok("Inspection status updated successfully", updated)).build();
    }

    @Inject
    SyncService syncService;

    @POST
    @Path("/sync")
    public Response sync(SyncBatchRequest req) {
        SyncBatchResponse result = syncService.processBatch(req);
        return Response.ok(ApiResponse.ok("Sync processed successfully", result)).build();
    }
}