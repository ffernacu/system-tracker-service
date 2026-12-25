package com.mitocode.system.trackerservice.infrastructure.output.client.nominatim;

import com.mitocode.system.trackerservice.domain.model.GeoLocation;
import com.mitocode.system.trackerservice.domain.service.GeocodingService;
import com.mitocode.system.trackerservice.domain.service.TrackerMetrics;
import com.mitocode.system.trackerservice.infrastructure.output.client.exception.ExternalServiceException;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.WebApplicationException;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.rest.client.inject.RestClient;

import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

/**
 * Adaptador de salida (infrastructure.output.client.nominatim) que implementa el
 * puerto de dominio {@link GeocodingService} sobre el cliente REST de Nominatim.
 * Traduce los DTO del proveedor al modelo de dominio en este límite y convierte
 * los fallos del proveedor en {@link ExternalServiceException}.
 */
@Slf4j
@ApplicationScoped
public class NominatimGeocodingAdapter implements GeocodingService {

    private static final String SERVICE_NAME = "nominatim";

    private final NominatimClient client;

    private final TrackerMetrics metrics;

    // @RestClient es el qualifier CDI que distingue el cliente REST generado de otros beans.
    @Inject
    public NominatimGeocodingAdapter(@RestClient NominatimClient client, TrackerMetrics metrics) {
        this.client = client;
        this.metrics = metrics;
    }

    /**
     * Geocodificación directa: dirección → coordenadas.
     *
     * @param address dirección o lugar a buscar; si es vacío devuelve {@code Optional.empty()}
     * @return la mejor coincidencia o vacío si no hay resultados
     */
    @Override
    public Uni<Optional<GeoLocation>> search(String address) {
        if (address == null || address.isBlank()) {
            return Uni.createFrom().item(Optional.empty());
        }

        return instrumented(TrackerMetrics.OPERATION_SEARCH,
                () -> call("search",() -> client.search(address, NominatimClient.FORMAT_JSONV2, 1, 1))
                        .map(results -> firstLocation(results, address))
        );
    }

    /**
     * Geocodificación inversa: coordenadas → dirección.
     *
     * @param latitude  latitud en grados decimales
     * @param longitude longitud en grados decimales
     * @return la ubicación encontrada o vacío si no hay resultados
     */
    @Override
    public Uni<Optional<GeoLocation>> reverse(double latitude, double longitude) {
        return call("reverse", () -> client.reverse(latitude, longitude, NominatimClient.FORMAT_JSONV2, 1))
                .map(result -> toLocation(result, latitude, longitude));
    }

    private Optional<GeoLocation> firstLocation(List<NominatimPlaceDto> results, String address) {
        if (results == null || results.isEmpty()) {
            return Optional.empty();
        }
        try {
            return Optional.of(results.get(0).toDomain());
        } catch (NumberFormatException e) {
            log.warn("Nominatim returned unparseable coordinates for address '{}'", address);
            return Optional.empty();
        }
    }

    private Optional<GeoLocation> toLocation(NominatimPlaceDto result, double latitude, double longitude) {
        if (result == null || result.latitude() == null || result.longitude() == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(result.toDomain());
        } catch (NumberFormatException e) {
            log.warn("Nominatim returned unparseable coordinates for lat={} lon={}", latitude, longitude);
            return Optional.empty();
        }
    }

    /**
     * Ejecuta una llamada al proveedor traduciendo sus fallos. Sin esto, el
     * status que devuelve Nominatim se reenviaría tal cual a nuestro cliente.
     *
     * @param operation nombre de la operación, solo para el log
     * @param call      llamada al cliente REST
     * @param <T>       tipo de la respuesta
     * @return la respuesta del proveedor
     * @throws ExternalServiceException si el proveedor responde con error o no responde
     */
    private <T> Uni<T> call(String operation, Supplier<Uni<T>> call) {
        return call.get()
                .onFailure().transform(failure -> toExternalServiceException(operation, failure));
    }

    /**
     * Convierte el fallo del proveedor en {@link ExternalServiceException},
     * distinguiendo un error de respuesta de una caída o timeout de conexión.
     *
     * @param operation nombre de la operación, solo para el log
     * @param failure   causa original propagada por la cadena reactiva
     * @return la excepción a propagar
     */
    private ExternalServiceException toExternalServiceException(String operation, Throwable failure) {
        if (failure instanceof WebApplicationException e) {
            int upstreamStatus = e.getResponse() == null ? 0 : e.getResponse().getStatus();
            log.warn("Nominatim {} failed with upstream status {}", operation, upstreamStatus);
            return new ExternalServiceException(SERVICE_NAME, upstreamStatus, false,
                    "Nominatim " + operation + " call failed", e);
        }
        boolean timeout = isTimeout(failure);
        log.warn("Nominatim {} call failed: {}", operation, failure.getMessage());
        return new ExternalServiceException(SERVICE_NAME, 0, timeout,
                "Nominatim " + operation + " call failed", failure);
    }

    private static boolean isTimeout(Throwable throwable) {
        for (Throwable cause = throwable; cause != null; cause = cause.getCause()) {
            if (cause instanceof SocketTimeoutException || cause instanceof TimeoutException) {
                return true;
            }
        }
        return false;
    }

    /**
     * Mide la llamada y registra su resultado. El cronómetro arranca dentro de
     * {@code deferred} porque {@link Uni} es lazy: si se arrancara al ensamblar,
     * se mediría el tiempo de construcción de la cadena y no el de la llamada.
     * Cada reintento de {@code RouteSummaryUseCase} vuelve a suscribirse y, por
     * tanto, se mide como una llamada independiente.
     */
    private Uni<Optional<GeoLocation>> instrumented(
            String operation, Supplier<Uni<Optional<GeoLocation>>> operationCall) {

        return Uni.createFrom().deferred(() -> {
            long startNanos = System.nanoTime();
            return operationCall.get()
                    .onItemOrFailure().invoke((result, failure) ->
                            metrics.geocodingCompleted(operation, outcome(result, failure),
                                    Duration.ofNanos(System.nanoTime() - startNanos)));
        });
    }

    private static String outcome(Optional<GeoLocation> result, Throwable failure) {
        if (failure != null) {
            return failure instanceof ExternalServiceException external && external.isTimeout()
                    ? TrackerMetrics.OUTCOME_TIMEOUT
                    : TrackerMetrics.OUTCOME_ERROR;
        }
        return result != null && result.isPresent()
                ? TrackerMetrics.OUTCOME_FOUND
                : TrackerMetrics.OUTCOME_NOT_FOUND;
    }
}
