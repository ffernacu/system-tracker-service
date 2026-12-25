package com.mitocode.system.trackerservice.infrastructure.input.filter;

import com.mitocode.system.trackerservice.application.RequestContext;
import com.mitocode.system.trackerservice.domain.dto.ErrorResponseDto;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import jakarta.annotation.Priority;
import jakarta.inject.Inject;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.*;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;

import java.util.List;
import java.util.Optional;

/**
 * Filtro de entrada y salida que exige el header {@code traceparent} (W3C Trace
 * Context) y registra el ciclo completo de la petición.
 * <p>
 * Además de loguear, llena el {@link RequestContext} con los datos de la petición.
 * <p>
 * El {@code trace_id} y el {@code span_id} se toman del span que crea
 * OpenTelemetry, de modo que coinciden con la traza exportada; el
 * {@code parent_id} es el del header recibido.
 */
@PreMatching // Ese código corre justo al entrar la petición HTTP, antes de llegar al recurso REST
@Priority(Priorities.USER - 100)
@Provider
@Slf4j
public class RequestResponseLoggingFilter implements ContainerRequestFilter, ContainerResponseFilter {

    public static final String TRACEPARENT_HEADER = "traceparent";

    private final RequestContext requestContext;

    @Inject
    public RequestResponseLoggingFilter(RequestContext requestContext) {
        this.requestContext = requestContext;
    }

    @Override
    public void filter(ContainerRequestContext request) {
        Optional<Traceparent> parsed = Traceparent.parse(request.getHeaderString(TRACEPARENT_HEADER));
        if (parsed.isEmpty()) {
            // En un filtro @PreMatching la respuesta se aborta antes de resolver la
            // ruta, así que no pasan los exception mappers: el ErrorResponseDto se
            // construye aquí para que el formato sea el mismo que en el resto de la API.
            request.abortWith(Response
                    .status(Response.Status.BAD_REQUEST)
                    .entity(ErrorResponseDto.of(
                            Response.Status.BAD_REQUEST.getStatusCode(),
                            Response.Status.BAD_REQUEST.getReasonPhrase(),
                            "Missing or invalid 'traceparent' header",
                            path(request),
                            List.of()))
                    .build());
            return;
        }

        Traceparent traceparent = parsed.get();
        SpanContext spanContext = Span.current().getSpanContext();
        String traceId = spanContext.isValid() ? spanContext.getTraceId() : traceparent.traceId();
        //el spanId se crea de forma automática por el SDK de OpenTelemetry
        String spanId = spanContext.isValid() ? spanContext.getSpanId() : traceparent.parentId();

        String rootPath = rootPath(request);
        String path = path(request);
        requestContext.setTraceId(traceId);
        requestContext.setSpanId(spanId);
        requestContext.setParentId(traceparent.parentId());
        requestContext.setMethod(request.getMethod());
        requestContext.setRootPath(rootPath);
        requestContext.setPath(path);
        requestContext.setEndpoint(endpoint(rootPath, path));
        requestContext.setStartNanos(System.nanoTime());

        MDC.put(TraceMdcKeys.TRACE_ID, traceId);
        MDC.put(TraceMdcKeys.SPAN_ID, spanId);
        MDC.put(TraceMdcKeys.PARENT_ID, traceparent.parentId());

        log.info("[START] - REQUEST: method={}, rootPath={}, path={}, endpoint={}",
                requestContext.getMethod(), rootPath, path, requestContext.getEndpoint());
    }

    @Override
    public void filter(ContainerRequestContext request, ContainerResponseContext response) {
        try {
            int status = response.getStatus();
            long durationMs = requestContext.durationMs();
            if (status >= 200 && status < 400) {
                log.info("[END] - RESPONSE: statusCode={}, duration={}ms", status, durationMs);
            } else {
                log.error("[END] - RESPONSE: statusCode={}, duration={}ms", status, durationMs);
            }
        } finally {
            // El MDC es por hilo: se limpia para no contaminar la siguiente petición.
            MDC.remove(TraceMdcKeys.TRACE_ID);
            MDC.remove(TraceMdcKeys.SPAN_ID);
            MDC.remove(TraceMdcKeys.PARENT_ID);
        }
    }

    /**
     * En la fase de pre-matching el {@code UriInfo} todavía no tiene la ruta
     * resuelta, así que se usa la URI de la petición como respaldo.
     */
    private static String path(ContainerRequestContext request) {
        try {
            return request.getUriInfo().getPath();
        } catch (RuntimeException e) {
            return request.getUriInfo().getRequestUri().getPath();
        }
    }

    /**
     * Root path de la aplicación ({@code quarkus.http.root-path}). Se toma de la
     * URI base de la petición en lugar de inyectar la configuración, así siempre
     * refleja el valor vigente. Devuelve {@code "/"} si se sirve en la raíz.
     */
    private static String rootPath(ContainerRequestContext request) {
        String basePath = request.getUriInfo().getBaseUri().getPath();
        if (basePath == null || basePath.isEmpty()) {
            return "/";
        }
        return basePath.length() > 1 && basePath.endsWith("/")
                ? basePath.substring(0, basePath.length() - 1)
                : basePath;
    }

    /**
     * Endpoint tal como lo ve el cliente: el root path más el path del recurso.
     * {@code UriInfo.getPath()} no incluye el root path, por eso hay que unirlos.
     *
     * @param rootPath root path ya normalizado (sin barra final)
     * @param path     path del recurso
     * @return la ruta completa de la petición
     */
    private static String endpoint(String rootPath, String path) {
        String normalizedPath = path.startsWith("/") ? path : "/" + path;
        return "/".equals(rootPath) ? normalizedPath : rootPath + normalizedPath;
    }
}
