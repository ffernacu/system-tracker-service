package com.mitocode.system.trackerservice.infrastructure.input.filter;

import com.mitocode.system.trackerservice.domain.service.TrackerMetrics;
import jakarta.annotation.Priority;
import jakarta.inject.Inject;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.ext.Provider;

import java.time.Duration;

/**
 * Filtro de entrada que registra una métrica de negocio por cada llamada REST
 * atendida por un recurso JAX-RS: contador y duración por plantilla de endpoint,
 * verbo y status.
 * <p>
 * Se usa la plantilla del recurso ({@code /tracker-events/{id}}) y no la ruta
 * real: si se usara el path con el UUID o el código de envío, cada petición
 * crearía una serie temporal nueva (cardinalidad explosiva).
 * <p>
 * La prioridad es menor que la de {@code RequestResponseLoggingFilter}: si ese
 * filtro aborta por falta de {@code traceparent}, este ni siquiera arranca el
 * cronómetro y la petición rechazada no se cuenta.
 */
@Provider
@PreMatching
@Priority(Priorities.USER - 50)
public class RestMetricsFilter implements ContainerRequestFilter, ContainerResponseFilter {

    private static final String START_NANOS_PROPERTY = RestMetricsFilter.class.getName() + ".startNanos";
    private static final String UNMATCHED = "unmatched";

    private final TrackerMetrics metrics;

    @Context
    ResourceInfo resourceInfo;

    @Inject
    public RestMetricsFilter(TrackerMetrics metrics) {
        this.metrics = metrics;
    }

    @Override
    public void filter(ContainerRequestContext request) {
        request.setProperty(START_NANOS_PROPERTY, System.nanoTime());
    }

    @Override
    public void filter(ContainerRequestContext request, ContainerResponseContext response) {
        Object start = request.getProperty(START_NANOS_PROPERTY);
        if (!(start instanceof Long startNanos)) {
            return;
        }

        metrics.restRequestCompleted(
                endpoint(resourceInfo),
                request.getMethod(),
                response.getStatus(),
                Duration.ofNanos(System.nanoTime() - startNanos));
    }

    /**
     * Arma la plantilla a partir de las anotaciones {@link Path} de la clase y
     * del método. Si la petición no llegó a un recurso (por ejemplo, una ruta
     * inexistente) se usa {@code unmatched}, que es un valor acotado.
     */
    private static String endpoint(ResourceInfo info) {
        if (info == null || info.getResourceClass() == null || info.getResourceMethod() == null) {
            return UNMATCHED;
        }
        String endpoint = path(info.getResourceClass().getAnnotation(Path.class))
                + path(info.getResourceMethod().getAnnotation(Path.class));
        return endpoint.isEmpty() ? "/" : endpoint;
    }

    private static String path(Path annotation) {
        if (annotation == null || annotation.value().isBlank()) {
            return "";
        }
        return annotation.value().startsWith("/") ? annotation.value() : "/" + annotation.value();
    }
}
