package com.mitocode.system.trackerservice.infrastructure.output.health;

import com.mitocode.system.trackerservice.infrastructure.output.client.nominatim.NominatimClient;
import com.mitocode.system.trackerservice.infrastructure.output.client.nominatim.NominatimStatusDto;
import io.smallrye.health.api.AsyncHealthCheck;
import io.smallrye.health.api.HealthGroup;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.health.HealthCheckResponse;
import org.eclipse.microprofile.health.HealthCheckResponseBuilder;
import org.eclipse.microprofile.rest.client.inject.RestClient;

import java.time.Duration;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Health check del proveedor de geocodificación. Consulta {@code GET /status}
 * de Nominatim y reporta el resultado en el grupo {@code dependencies}, no en
 * readiness: una caída del proveedor no debe sacar de rotación a la aplicación,
 * porque consultar eventos no requiere geocodificar.
 * <p>
 * El check es reactivo ({@link AsyncHealthCheck}) y tiene timeout propio y una
 * caché corta: sin ella, cada sonda de Kubernetes golpearía al proveedor y
 * llenaría el log del {@code RestClientLoggingFilter}.
 * <p>
 * Arranca apagado ({@code tracker.health.nominatim.enabled=false}) para no
 * consumir la política de uso de Nominatim en local ni en los tests.
 */
@Slf4j
@ApplicationScoped
@HealthGroup("dependencies")
public class NominatimHealthCheck implements AsyncHealthCheck {

    private static final String NAME = "Nominatim geocoding service";

    private final NominatimClient client;
    private final boolean enabled;
    private final Duration timeout;
    private final Duration cacheTtl;
    private final AtomicReference<CachedResponse> cache = new AtomicReference<>();

    @Inject
    public NominatimHealthCheck(
            @RestClient NominatimClient client,
            @ConfigProperty(name = "tracker.health.nominatim.enabled", defaultValue = "false") boolean enabled,
            @ConfigProperty(name = "tracker.health.nominatim.timeout", defaultValue = "1s") Duration timeout,
            @ConfigProperty(name = "tracker.health.nominatim.cache-ttl", defaultValue = "30s") Duration cacheTtl) {
        this.client = client;
        this.enabled = enabled;
        this.timeout = timeout;
        this.cacheTtl = cacheTtl;
    }

    @Override
    public Uni<HealthCheckResponse> call() {
        if (!enabled) {
            // Un check deshabilitado no debe marcar el grupo como DOWN.
            return Uni.createFrom().item(HealthCheckResponse.named(NAME)
                    .up()
                    .withData("enabled", false)
                    .build());
        }

        CachedResponse cached = cache.get();
        if (cached != null && !cached.isExpired(cacheTtl)) {
            return Uni.createFrom().item(cached.response());
        }

        return client.status()
                .ifNoItem().after(timeout)
                .failWith(() -> new TimeoutException("Nominatim status check timed out"))
                .map(NominatimHealthCheck::upOrDown)
                .onFailure().recoverWithItem(NominatimHealthCheck::down)
                .invoke(response -> cache.set(new CachedResponse(response, System.nanoTime())));
    }

    /**
     * Traduce el payload del proveedor. {@code status=0} es OK; cualquier otro
     * valor (o un payload vacío) se reporta DOWN.
     */
    private static HealthCheckResponse upOrDown(NominatimStatusDto status) {
        HealthCheckResponseBuilder builder = HealthCheckResponse.named(NAME);
        Integer providerStatus = status == null ? null : status.status();
        if (Integer.valueOf(0).equals(providerStatus)) {
            return builder.up()
                    .withData("providerStatus", providerStatus.longValue())
                    .build();
        }
        return builder.down()
                .withData("providerStatus", providerStatus == null ? -1L : providerStatus.longValue())
                .withData("providerMessage", status == null ? "empty response" : String.valueOf(status.message()))
                .build();
    }

    private static HealthCheckResponse down(Throwable failure) {
        log.debug("Nominatim health check failed: {}", failure.getMessage());
        return HealthCheckResponse.named(NAME)
                .down()
                .withData("error", failure.getClass().getSimpleName())
                .build();
    }

    /**
     * Respuesta cacheada y momento (en {@link System#nanoTime()}) en que se
     * obtuvo. Se cachean también los DOWN para no golpear al proveedor cuando
     * está caído.
     */
    private record CachedResponse(HealthCheckResponse response, long storedAtNanos) {

        boolean isExpired(Duration ttl) {
            return System.nanoTime() - storedAtNanos >= ttl.toNanos();
        }
    }
}
