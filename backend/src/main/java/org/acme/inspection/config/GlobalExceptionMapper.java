package org.acme.inspection.config;

import java.util.List;

import org.acme.inspection.dto.ApiResponse;
import org.acme.inspection.dto.FieldErrorItem;
import org.acme.inspection.service.ConflictException;
import org.acme.inspection.service.DomainValidationException;
import org.acme.inspection.service.ResourceNotFoundException;

import jakarta.validation.ConstraintViolationException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
public class GlobalExceptionMapper implements ExceptionMapper<Throwable> {

    @Override
    public Response toResponse(Throwable ex) {
        if (ex instanceof DomainValidationException dve) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ApiResponse.error(dve.getMessage(), dve.getErrors()))
                    .build();
        }
        if (ex instanceof ConstraintViolationException cve) {
            List<FieldErrorItem> errors = cve.getConstraintViolations().stream()
                    .map(v -> new FieldErrorItem(v.getPropertyPath().toString(), v.getMessage()))
                    .toList();
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ApiResponse.error("Validation failed", errors))
                    .build();
        }
        if (ex instanceof ResourceNotFoundException rnfe) {
            return Response.status(Response.Status.NOT_FOUND)
                    .entity(ApiResponse.error(rnfe.getMessage(), List.of()))
                    .build();
        }
        if (ex instanceof ConflictException ce) {
            return Response.status(Response.Status.CONFLICT)
                    .entity(ApiResponse.error(ce.getMessage(), ce.getErrors()))
                    .build();
        }
        return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .entity(ApiResponse.error("Internal server error", List.of()))
                .build();
    }

}
