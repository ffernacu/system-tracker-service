package com.mitocode.system.trackerservice.infrastructure.input.exception;

import com.mitocode.system.trackerservice.domain.dto.ErrorResponseDto;
import com.mitocode.system.trackerservice.infrastructure.output.client.exception.ExternalServiceException;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

/**
 * Exception mapper que traduce un fallo de un servicio externo a {@code 502 Bad
 * Gateway}, o a {@code 504 Gateway Timeout} si fue un timeout. El status que
 * devolvió el proveedor se registra en el log, pero no se expone al cliente.
 */
@Provider
@Slf4j
public class ExternalServiceExceptionMapper implements ExceptionMapper<ExternalServiceException> {

    private static final int BAD_GATEWAY = 502;
    private static final int GATEWAY_TIMEOUT = 504;

    @Context
    UriInfo uriInfo;

    @Override
    public Response toResponse(ExternalServiceException exception) {
        int status = exception.isTimeout() ? GATEWAY_TIMEOUT : BAD_GATEWAY;

        log.error("External service '{}' failed (upstream status={}, timeout={})",
                exception.getService(), exception.getUpstreamStatus(), exception.isTimeout(), exception);

        return Response.status(status)
                .entity(ErrorResponseDto.of(
                        status,
                        Response.Status.fromStatusCode(status).getReasonPhrase(),
                        "External service '" + exception.getService() + "' failed",
                        uriInfo == null ? null : uriInfo.getPath(),
                        List.of()))
                .build();
    }
}
