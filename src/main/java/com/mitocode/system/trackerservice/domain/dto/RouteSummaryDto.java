package com.mitocode.system.trackerservice.domain.dto;

import com.mitocode.system.trackerservice.domain.model.RouteSummary;
import io.quarkus.runtime.annotations.RegisterForReflection;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Contrato de salida del resumen de ruta de un envío. Solo la infraestructura
 * (principalmente {@code input/rest}) debe referenciar este tipo; el modelo de
 * dominio {@link RouteSummary} nunca se expone hacia afuera.
 *
 * @param shipmentCode  código del envío
 * @param totalEvents   número total de eventos
 * @param firstEventAt  momento del primer evento (UTC); {@code null} si no hay
 * @param lastEventAt   momento del último evento (UTC); {@code null} si no hay
 * @param origin        ubicación de origen resuelta; {@code null} si faltó
 * @param destination   ubicación de destino resuelta; {@code null} si faltó
 * @param distanceKm    distancia en kilómetros entre primer y último punto
 * @param degraded      {@code true} si alguna geocodificación faltó
 */
// @RegisterForReflection: el recurso devuelve Response, así que Quarkus no infiere
// el tipo a serializar; sin esto la imagen nativa falla al serializar el DTO.
@RegisterForReflection
public record RouteSummaryDto(
        UUID shipmentCode,
        long totalEvents,
        OffsetDateTime firstEventAt,
        OffsetDateTime lastEventAt,
        GeoLocationDto origin,
        GeoLocationDto destination,
        double distanceKm,
        boolean degraded) {

    /**
     * Crea el DTO a partir del modelo de dominio.
     *
     * @param summary resumen de dominio
     * @return el DTO equivalente
     */
    public static RouteSummaryDto from(RouteSummary summary) {
        return new RouteSummaryDto(
                summary.shipmentCode(),
                summary.totalEvents(),
                summary.firstEventAt(),
                summary.lastEventAt(),
                summary.origin().map(GeoLocationDto::from).orElse(null),
                summary.destination().map(GeoLocationDto::from).orElse(null),
                summary.distanceKm(),
                summary.degraded());
    }
}
