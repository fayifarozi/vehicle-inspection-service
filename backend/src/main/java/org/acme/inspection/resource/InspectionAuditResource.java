package org.acme.inspection.resource;

import java.util.List;

import org.acme.inspection.dto.ApiResponse;
import org.acme.inspection.dto.AuditLogResponse;
import org.acme.inspection.service.AuditService;

import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

@Path("/api/v1/inspections/{id}/audit")
@Produces(MediaType.APPLICATION_JSON)
public class InspectionAuditResource {
    @Inject
    AuditService auditService;

    @GET
    public ApiResponse<List<AuditLogResponse>> getAudit(@PathParam("id") Long id) {
        return ApiResponse.ok("Audit log retrived successful", auditService.listByInspectionId(id));
    }
}
