package com.mitocode.system.trackerservice.application;

import jakarta.enterprise.context.RequestScoped;
import lombok.Getter;
import lombok.Setter;

/**
 * Estado de la petición en curso: datos de la petición y de trazabilidad. Vive
 * exactamente lo que dura la petición, así que no hay que limpiarlo entre
 * llamadas.
 * <p>
 * Vive en {@code application} y no en {@code domain} (que no puede llevar
 * anotaciones de framework) ni en {@code infrastructure} (obligaría a esta capa a
 * depender hacia afuera). No depende de slf4j: el MDC es un asunto de logging y
 * se queda en el filtro.
 */
@RequestScoped
@Getter
@Setter
public class RequestContext {

    private String traceId;
    private String spanId;
    private String parentId;
    private String method;
    private String rootPath;
    private String path;
    private String endpoint;
    private long startNanos;

    /**
     * @return la duración de la petición en milisegundos, o {@code 0} si el filtro
     *         todavía no fijó el inicio (por ejemplo, en una petición abortada)
     */
    public long durationMs() {
        return startNanos == 0L ? 0L : (System.nanoTime() - startNanos) / 1_000_000;
    }
}
