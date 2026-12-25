package com.mitocode.system.trackerservice.application;

import com.mitocode.system.trackerservice.domain.dto.GenericResponseDto;
import com.mitocode.system.trackerservice.domain.dto.RouteSummaryDto;
import com.mitocode.system.trackerservice.domain.model.GeoLocation;
import com.mitocode.system.trackerservice.domain.model.RouteSummary;
import com.mitocode.system.trackerservice.domain.model.ShipmentSnapshot;
import com.mitocode.system.trackerservice.domain.model.TrackerEvent;
import com.mitocode.system.trackerservice.domain.service.GeocodingService;
import com.mitocode.system.trackerservice.domain.service.TrackerEventRepository;
import com.mitocode.system.trackerservice.domain.service.TrackerMetrics;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.NotFoundException;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeoutException;

/**
 * Caso de uso que arma el resumen de ruta de un envío. Es el ejemplo de
 * composición reactiva del servicio:
 * <ul>
 *   <li>la lectura de base de datos va en <b>una sola llamada</b> (una sola
 *       sesión) y se resuelve de forma secuencial;</li>
 *   <li>las dos geocodificaciones (origen y destino), que son independientes y no
 *       tocan la base de datos, se lanzan <b>en paralelo</b> con
 *       {@link Uni#combine()};</li>
 *   <li>cada geocodificación se protege con timeout, reintentos y una degradación
 *       que evita tumbar el resumen completo.</li>
 * </ul>
 * La base de datos no se combina con {@code Uni.combine()}: la guía de Hibernate
 * Reactive desaconseja mezclar composición paralela con métodos anotados de
 * transacción, porque comparten la misma transacción.
 */
@ApplicationScoped
public class RouteSummaryUseCase {

    private static final int HTTP_OK = 200;

    // Presupuesto de espera de una geocodificación: evita colgar el endpoint si
    // Nominatim deja de responder (los timeouts del REST client siguen vigentes).
    private static final Duration GEOCODING_TIMEOUT = Duration.ofSeconds(3);
    // Reintentos con backoff para fallos transitorios del proveedor.
    private static final int GEOCODING_MAX_RETRIES = 2;
    private static final Duration GEOCODING_RETRY_INITIAL_BACKOFF = Duration.ofMillis(200);
    private static final Duration GEOCODING_RETRY_MAX_BACKOFF = Duration.ofSeconds(2);
    // Límite de llamadas concurrentes: la política de uso de Nominatim no admite
    // ráfagas agresivas.
    private static final int MAX_CONCURRENT_GEOCODING = 2;

    private final GeocodingService geocodingService;
    private final TrackerEventRepository trackerEventRepository;
    private final TrackerMetrics metrics;

    public RouteSummaryUseCase(GeocodingService geocodingService, TrackerEventRepository trackerEventRepository, TrackerMetrics metrics) {
        this.geocodingService = geocodingService;
        this.trackerEventRepository = trackerEventRepository;
        this.metrics = metrics;
    }

    /**
     * Resumen de ruta de un envío: origen, destino, distancia y número de eventos.
     *
     * @param shipmentCode código del envío
     * @return un {@link Uni} con el response; falla con {@code 404} si el envío no
     *         tiene eventos
     */
    public Uni<GenericResponseDto<RouteSummaryDto>> summarize(UUID shipmentCode) {
        return trackerEventRepository.findRouteSnapshot(shipmentCode)
                .chain(snapshot -> snapshot.totalEvents() == 0
                        ? Uni.createFrom().failure(new NotFoundException(
                        "No tracker events found for shipment " + shipmentCode))
                        : buildSummary(snapshot));
    }

    /**
     * Lanza las dos geocodificaciones en paralelo y compone el resumen. El
     * {@code combine().all()} solo agrupa trabajo externo (no transaccional).
     *
     * @param snapshot fotografía de eventos del envío
     * @return un {@link Uni} con el response del resumen
     */
    private Uni<GenericResponseDto<RouteSummaryDto>> buildSummary(ShipmentSnapshot snapshot) {
        Uni<Optional<GeoLocation>> origin = resolveLocation(snapshot.firstEvent());
        Uni<Optional<GeoLocation>> destination = resolveLocation(snapshot.lastEvent());

        return Uni.combine().all()
                .unis(origin, destination)
                .with((resolvedOrigin, resolvedDestination) ->
                        RouteSummary.of(snapshot, resolvedOrigin, resolvedDestination)
                )
                // Se registra solo cuando el resumen existe: un 404 por envío
                // sin eventos no cuenta como resumen degradado.
                .invoke(summary -> metrics.routeSummaryCompleted(summary.degraded(), summary.distanceKm()))
                .map(RouteSummaryDto::from)
                .map(dto -> GenericResponseDto.of(HTTP_OK, dto));
    }

    /**
     * Resuelve la ubicación de un evento con timeout, reintentos y degradación.
     * Si el evento no existe, o si la geocodificación acaba fallando, emite vacío
     * en lugar de propagar el error: el resumen se devuelve marcado como
     * {@code degraded}.
     *
     * @param event evento del que se quiere la ubicación
     * @return un {@link Uni} con la ubicación o vacío
     */
    private Uni<Optional<GeoLocation>> resolveLocation(Optional<TrackerEvent> event) {
        return event
                .map(trackerEvent -> geocodingService
                        .reverse(trackerEvent.latitude(), trackerEvent.longitude())
                        .ifNoItem().after(GEOCODING_TIMEOUT)
                        .failWith(() -> new TimeoutException("Geocoding timed out"))
                        .onFailure().retry()
                        .withBackOff(GEOCODING_RETRY_INITIAL_BACKOFF, GEOCODING_RETRY_MAX_BACKOFF)
                        .atMost(GEOCODING_MAX_RETRIES)
                        .onFailure().recoverWithItem(Optional.<GeoLocation>empty()))
                .orElseGet(() -> Uni.createFrom().item(Optional.empty()));
    }
}
