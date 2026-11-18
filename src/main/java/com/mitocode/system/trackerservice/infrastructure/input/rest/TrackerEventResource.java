package com.mitocode.system.trackerservice.infrastructure.input.rest;

import com.mitocode.system.trackerservice.application.RouteSummaryUseCase;
import com.mitocode.system.trackerservice.application.TrackerEventUseCase;
import com.mitocode.system.trackerservice.domain.dto.GenericResponseDto;
import com.mitocode.system.trackerservice.domain.dto.TrackerEventDto;
import com.mitocode.system.trackerservice.domain.dto.TrackerEventResponseDto;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.List;
import java.util.UUID;

/**
 * Adaptador de entrada (infrastructure.input.rest) que expone el registro y la
 * consulta de eventos de tracking. No mapea ni calcula nada: el caso de uso le
 * entrega el {@link GenericResponseDto} ya armado y este recurso solo lo
 * transporta, tomando el status HTTP del propio DTO.
 */
@Path("/tracker-events")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class TrackerEventResource {

    private static final String DEFAULT_PAGE = "1";
    private static final String DEFAULT_SIZE = "10";

    private final TrackerEventUseCase trackerEventUseCase;

    private final RouteSummaryUseCase routeSummaryUseCase;

    @Inject
    public TrackerEventResource(TrackerEventUseCase trackerEventUseCase, RouteSummaryUseCase routeSummaryUseCase) {
        this.trackerEventUseCase = trackerEventUseCase;
        this.routeSummaryUseCase = routeSummaryUseCase;
    }

    /**
     * Registra un evento de tracking a partir de las coordenadas enviadas.
     *
     * @param request body JSON con {@code shipment_code}, {@code latitude} y {@code longitude}
     * @return 201 con el evento creado y cabecera {@code Location};
     *         400 si el body no cumple las validaciones;
     *         404 si no se pudo resolver la dirección de las coordenadas
     */
    @POST
    public Uni<Response> register(
            @Valid @NotNull(message = "Request body must not be empty") TrackerEventDto request) {

        UUID shipmentCode = UUID.fromString(request.shipmentCode());

        return trackerEventUseCase.register(shipmentCode, request.latitude(), request.longitude())
                .map(optional -> optional.orElseThrow(() -> new NotFoundException(
                        "No geocoding result found for latitude=" + request.latitude()
                                + ", longitude=" + request.longitude())))
                .map(TrackerEventResource::toResponse);

    }

    /**
     * Consulta un evento de tracking por su identificador.
     *
     * @param id identificador del evento en formato UUID
     * @return 200 con el evento; 400 si el id no es un UUID; 404 si no existe
     */
    @GET
    @Path("/{id}")
    public Uni<Response> findById(
            // Se usa el nombre completo de la anotación porque java.util.UUID ya está importado.
            @PathParam("id")
            @org.hibernate.validator.constraints.UUID(message = "Path parameter 'id' must be a valid UUID") String id) {

        return trackerEventUseCase
                .findById(UUID.fromString(id))
                .map(optional -> optional.orElseThrow(
                        () -> new NotFoundException("Tracker event not found: " + id))
                ).map(TrackerEventResource::toResponse);

    }

    /**
     * Consulta paginada de eventos. Sin {@code shipmentCode} devuelve todos los
     * registros; con él, solo los del envío indicado.
     *
     * @param shipmentCode código del envío (opcional)
     * @param page         página solicitada (1-based, por defecto 1)
     * @param size         tamaño de página (por defecto 10, máximo 100)
     * @return 200 con la página de eventos; 400 si el UUID o la paginación no son válidos
     */
    @GET
    public Uni<Response> findAll(
            @QueryParam("shipmentCode")
            @org.hibernate.validator.constraints.UUID(message = "Query parameter 'shipmentCode' must be a valid UUID")
            String shipmentCode,

            @QueryParam("page")
            @DefaultValue(DEFAULT_PAGE)
            @Min(value = 1, message = "Query parameter 'page' must be greater than or equal to 1")
            int page,

            @QueryParam("size")
            @DefaultValue(DEFAULT_SIZE)
            @Min(value = 1, message = "Query parameter 'size' must be greater than or equal to 1")
            @Max(value = 10, message = "Query parameter 'size' must be less than or equal to 100")
            int size) {

        Uni<GenericResponseDto<List<TrackerEventResponseDto>>> response =
                shipmentCode == null || shipmentCode.isBlank()
                        ? trackerEventUseCase.findAll(page, size)
                        : trackerEventUseCase.findByShipmentCode(UUID.fromString(shipmentCode), page, size);

        return response.map(TrackerEventResource::toResponse);
    }


    /**
     * Resumen de ruta de un envío: origen, destino, distancia y total de eventos.
     * Las dos geocodificaciones (origen y destino) se resuelven en paralelo; si
     * alguna falla, el resumen se devuelve marcado como {@code degraded} en lugar
     * de fallar por completo.
     *
     * @param shipmentCode código del envío en formato UUID
     * @return 200 con el resumen; 400 si el UUID no es válido; 404 si el envío no
     *         tiene eventos
     */
    @GET
    @Path("/{shipmentCode}/route-summary")
    public Uni<Response> routeSummary(
            @PathParam("shipmentCode")
            @org.hibernate.validator.constraints.UUID(message = "Path parameter 'shipmentCode' must be a valid UUID")
            String shipmentCode) {

        return routeSummaryUseCase.summarize(UUID.fromString(shipmentCode))
                .map(TrackerEventResource::toResponse);
    }

    /**
     * El recurso solo transporta el DTO: toma el status HTTP del propio response.
     */
    private static Response toResponse(GenericResponseDto<?> response) {
        return Response.status(response.statusCode()).entity(response).build();
    }
}
