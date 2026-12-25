package com.mitocode.system.trackerservice.application;

import com.mitocode.system.trackerservice.domain.dto.GenericResponseDto;
import com.mitocode.system.trackerservice.domain.dto.TrackerEventResponseDto;
import com.mitocode.system.trackerservice.domain.model.GeoLocation;
import com.mitocode.system.trackerservice.domain.model.PageResult;
import com.mitocode.system.trackerservice.domain.model.TrackerEvent;
import com.mitocode.system.trackerservice.domain.service.GeocodingService;
import com.mitocode.system.trackerservice.domain.service.TrackerEventRepository;
import com.mitocode.system.trackerservice.domain.service.TrackerMetrics;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Caso de uso que orquesta el registro y la consulta de eventos de tracking.
 * Depende solo de puertos de dominio ({@link GeocodingService} y
 * {@link TrackerEventRepository}), nunca de detalles de infraestructura.
 * <p>
 * Es también quien construye el {@link GenericResponseDto}: mapea el dominio a
 * DTO, calcula los totales de paginación y fija el status code. Los recursos REST
 * solo transportan ese objeto.
 */
@ApplicationScoped
public class TrackerEventUseCase {

    private static final int HTTP_OK = 200;
    private static final int HTTP_CREATED = 201;

    private final GeocodingService geocodingService;
    private final TrackerEventRepository trackerEventRepository;
    private final TrackerMetrics metrics;

    @Inject
    public TrackerEventUseCase(GeocodingService geocodingService,
                               TrackerEventRepository trackerEventRepository, TrackerMetrics metrics) {
        this.geocodingService = geocodingService;
        this.trackerEventRepository = trackerEventRepository;
        this.metrics = metrics;
    }

    /**
     * Registra un evento de tracking: resuelve la dirección a partir de las
     * coordenadas (geocodificación inversa) y guarda el evento resultante.
     *
     * @param shipmentCode código del envío asociado
     * @param latitude     latitud en grados decimales (WGS84)
     * @param longitude    longitud en grados decimales (WGS84)
     * @return el evento registrado, o vacío si no se pudo resolver la dirección
     */
    public Uni<Optional<GenericResponseDto<TrackerEventResponseDto>>> register(UUID shipmentCode,
                                                                               double latitude,
                                                                               double longitude) {

        return geocodingService
                .reverse(latitude,longitude)
                .chain(location -> location
                        .map(geocoded -> persist(shipmentCode, latitude, longitude, geocoded))
                        .orElseGet(() -> Uni.createFrom().item(Optional.empty()))

                )
                // Los tags se mantienen acotados: el resultado del registro y
                // como mucho, una causa genérica. Nunca el shipment code.
                .onItem().invoke(optional -> {
                    if (optional.isPresent()) {
                        metrics.eventRegistered();
                    } else {
                        metrics.eventRegistrationFailed(TrackerMetrics.REASON_GEOCODING_NOT_FOUND);
                    }
                })
                .onFailure().invoke(failure ->
                        metrics.eventRegistrationFailed(TrackerMetrics.REASON_ERROR));
    }

    /**
     * Busca un evento de tracking por su identificador.
     *
     * @param id identificador del evento
     * @return el evento encontrado o vacío si no existe
     */
    public Uni<Optional<GenericResponseDto<TrackerEventResponseDto>>> findById(UUID id) {
        return trackerEventRepository
                .findById(id)
                .map(optional -> optional.map(TrackerEventResponseDto::from)
                        .map(dto -> GenericResponseDto.of(HTTP_OK, dto))
                );
    }

    /**
     * Recupera todos los eventos, del más reciente al más antiguo.
     *
     * @param page número de página (1-based)
     * @param size tamaño de página
     * @return la página de eventos
     */
    public Uni<GenericResponseDto<List<TrackerEventResponseDto>>> findAll(int page, int size) {
        return trackerEventRepository
                .findAll(page, size)
                .map(TrackerEventUseCase::toPagedResponse);
    }

    /**
     * Recupera el historial de eventos de un envío, del más reciente al más antiguo.
     *
     * @param shipmentCode código del envío
     * @param page         número de página (1-based)
     * @param size         tamaño de página
     * @return la página de eventos del envío
     */
    public Uni<GenericResponseDto<List<TrackerEventResponseDto>>> findByShipmentCode(UUID shipmentCode,
                                                                               int page,
                                                                               int size) {
        return trackerEventRepository.findByShipmentCode(shipmentCode, page, size)
                .map(TrackerEventUseCase::toPagedResponse);
    }

    /**
     * Traduce la página de dominio al response genérico, calculando los totales.
     *
     * @param result página devuelta por el puerto
     * @return el response paginado
     */
    private static GenericResponseDto<List<TrackerEventResponseDto>> toPagedResponse(PageResult<TrackerEvent> result) {
        List<TrackerEventResponseDto> data = result.content().stream()
                .map(TrackerEventResponseDto::from)
                .toList();
        return GenericResponseDto.paged(HTTP_OK, data, result.page(), result.totalPages(), result.totalElements());
    }

    /**
     * Arma y persiste el evento a partir de la ubicación ya resuelta.
     *
     * @param shipmentCode código del envío asociado
     * @param latitude     latitud reportada
     * @param longitude    longitud reportada
     * @param geocoded     ubicación resuelta por geocodificación inversa
     * @return un {@link Uni} con el evento persistido y su response
     */
    private Uni<Optional<GenericResponseDto<TrackerEventResponseDto>>> persist(UUID shipmentCode,
                                                                               double latitude,
                                                                               double longitude,
                                                                               GeoLocation geocoded) {
        TrackerEvent event = new TrackerEvent(
                UUID.randomUUID(),
                shipmentCode,
                latitude,
                longitude,
                geocoded.displayName(),
                geocoded.street(),
                geocoded.city(),
                geocoded.postalCode(),
                geocoded.country(),
                OffsetDateTime.now(ZoneOffset.UTC));

        return trackerEventRepository.save(event)
                .map(saved -> Optional.of(GenericResponseDto.of(HTTP_CREATED, TrackerEventResponseDto.from(saved))));
    }
}
