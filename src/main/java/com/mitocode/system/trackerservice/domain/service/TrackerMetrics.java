package com.mitocode.system.trackerservice.domain.service;

import java.time.Duration;

/**
 * Puerto de salida para registrar métricas de negocio. La capa de aplicación
 * depende de esta abstracción y nunca de Micrometer: así los casos de uso se
 * siguen probando con Mockito puro y el framework de métricas queda como un
 * detalle de infraestructura.
 * <p>
 * Las implementaciones deben usar solo tags de baja cardinalidad
 * ({@code operation}, {@code outcome}, {@code reason}, {@code degraded}). Nunca
 * códigos de envío, ids, direcciones ni coordenadas: cada valor distinto crea
 * una serie temporal nueva.
 */
public interface TrackerMetrics {
    //Variables constantes por debajo lo convierte a public static final
    String REASON_GEOCODING_NOT_FOUND = "geocoding_not_found";
    String REASON_ERROR = "error";

    String OPERATION_SEARCH = "search";
    String OPERATION_REVERSE = "reverse";

    String OUTCOME_FOUND = "found";
    String OUTCOME_NOT_FOUND = "not_found";
    String OUTCOME_ERROR = "error";
    String OUTCOME_TIMEOUT = "timeout";
    String OUTCOME_SUCCESS = "success";
    String OUTCOME_REDIRECT = "redirect";
    String OUTCOME_CLIENT_ERROR = "client_error";
    String OUTCOME_SERVER_ERROR = "server_error";

    String KAFKA_PROCESSED = "processed";
    String KAFKA_REJECTED = "rejected";
    String KAFKA_FAILED = "failed";

    /**
     * Un evento de tracking quedó persistido.
     */
    void eventRegistered();

    /**
     * Un registro de evento no pudo completarse.
     *
     * @param reason causa acotada del fallo (ver constantes {@code REASON_*})
     */
    void eventRegistrationFailed(String reason);

    /**
     * Se armó un resumen de ruta.
     *
     * @param degraded   {@code true} si faltó alguna geocodificación
     * @param distanceKm distancia calculada entre el primer y el último evento
     */
    void routeSummaryCompleted(boolean degraded, double distanceKm);

    /**
     * Un mensaje de Kafka terminó su procesamiento.
     *
     * @param outcome {@code processed}, {@code rejected} o {@code failed}
     */
    void trackingMessageConsumed(String outcome);

    /**
     * Terminó una llamada al proveedor de geocodificación.
     *
     * @param operation {@code search} o {@code reverse}
     * @param outcome   {@code found}, {@code not_found}, {@code error} o {@code timeout}
     * @param duration  duración real de la llamada
     */
    void geocodingCompleted(String operation, String outcome, Duration duration);

    /**
     * Terminó una operación de persistencia.
     *
     * @param operation nombre acotado de la operación ({@code save}, {@code find_by_id}, ...)
     * @param success   {@code true} si la operación emitió un resultado sin fallo
     * @param duration  duración de la operación
     */
    void persistenceOperationCompleted(String operation, boolean success, Duration duration);

    /**
     * Terminó una llamada REST de entrada. El endpoint debe ser la plantilla
     * del recurso ({@code /tracker-events/{id}}), nunca la ruta con los valores
     * reales: los ids y códigos de envío elevarían la cardinalidad.
     *
     * @param endpoint   plantilla del recurso
     * @param method     verbo HTTP
     * @param statusCode status HTTP devuelto
     * @param duration   duración de la petición
     */
    void restRequestCompleted(String endpoint, String method, int statusCode, Duration duration);
}
