package com.mitocode.system.trackerservice.infrastructure.output.metrics;

import com.mitocode.system.trackerservice.domain.service.TrackerMetrics;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * Adaptador de {@link TrackerMetrics} sobre Micrometer. Centraliza los nombres
 * y los tags de las métricas de negocio para que los casos de uso y los
 * adaptadores no manipulen {@link MeterRegistry} directamente.
 * <p>
 * En Prometheus los contadores se exportan con el sufijo {@code _total} y los
 * puntos del nombre se convierten en guiones bajos:
 * {@code tracker.events.registered} se ve como
 * {@code tracker_events_registered_total}.
 */
@ApplicationScoped
public class MicrometerTrackerMetrics implements TrackerMetrics {

    private final MeterRegistry registry;

    @Inject
    public MicrometerTrackerMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void eventRegistered() {
        registry.counter("tracker.events.registered").increment();
    }

    @Override
    public void eventRegistrationFailed(String reason) {
        registry.counter("tracker.events.registration.failed", "reason", reason).increment();
    }

    @Override
    public void routeSummaryCompleted(boolean degraded, double distanceKm) {
        registry.counter("tracker.route.summaries", "degraded", Boolean.toString(degraded)).increment();
        registry.summary("tracker.route.distance.km").record(distanceKm);
    }

    @Override
    public void trackingMessageConsumed(String outcome) {
        registry.counter("tracker.kafka.events", "outcome", outcome).increment();
    }

    @Override
    public void geocodingCompleted(String operation, String outcome, Duration duration) {
        registry.counter("tracker.geocoding.requests",
                "operation", operation, "outcome", outcome).increment();
        Timer.builder("tracker.geocoding.duration")
                .description("Duración de las geocodificaciones contra Nominatim")
                .tags("operation", operation, "outcome", outcome)
                .register(registry)
                .record(duration.toNanos(), TimeUnit.NANOSECONDS);
    }

    @Override
    public void persistenceOperationCompleted(String operation, boolean success, Duration duration) {
        Timer.builder("tracker.persistence.duration")
                .description("Duración de las operaciones de persistencia de eventos")
                .tags("operation", operation,
                        "outcome", success ? OUTCOME_SUCCESS : OUTCOME_ERROR)
                .register(registry)
                .record(duration.toNanos(), TimeUnit.NANOSECONDS);
    }

    @Override
    public void restRequestCompleted(String endpoint, String method, int statusCode, Duration duration) {
        String outcome = restOutcome(statusCode);
        registry.counter("tracker.rest.requests",
                "endpoint", endpoint,
                "method", method,
                "status", Integer.toString(statusCode),
                "outcome", outcome).increment();
        Timer.builder("tracker.rest.duration")
                .description("Duración de las llamadas REST de entrada")
                .tags("endpoint", endpoint, "method", method, "outcome", outcome)
                .register(registry)
                .record(duration.toNanos(), TimeUnit.NANOSECONDS);
    }

    private static String restOutcome(int statusCode) {
        if (statusCode >= 500) {
            return OUTCOME_SERVER_ERROR;
        }
        if (statusCode >= 400) {
            return OUTCOME_CLIENT_ERROR;
        }
        if (statusCode >= 300) {
            return OUTCOME_REDIRECT;
        }
        return OUTCOME_SUCCESS;
    }
}
