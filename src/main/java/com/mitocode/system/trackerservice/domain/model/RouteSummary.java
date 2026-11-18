package com.mitocode.system.trackerservice.domain.model;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Resumen de la ruta de un envío: origen y destino resueltos, distancia recorrida
 * y número de eventos. Es el modelo que arma el caso de uso a partir de la
 * {@link ShipmentSnapshot} y de las geocodificaciones de los extremos.
 *
 * @param shipmentCode  código del envío
 * @param totalEvents   número total de eventos
 * @param firstEventAt  momento del primer evento (UTC); {@code null} si no hay
 * @param lastEventAt   momento del último evento (UTC); {@code null} si no hay
 * @param origin        ubicación resuelta del primer punto; vacío si la
 *                      geocodificación no devolvió nada
 * @param destination   ubicación resuelta del último punto; vacío si la
 *                      geocodificación no devolvió nada
 * @param distanceKm    distancia en kilómetros entre el primer y el último punto
 * @param degraded      {@code true} si alguna geocodificación faltó y el resumen
 *                      se devuelve sin dirección
 */
public record RouteSummary(
        UUID shipmentCode,
        long totalEvents,
        OffsetDateTime firstEventAt,
        OffsetDateTime lastEventAt,
        Optional<GeoLocation> origin,
        Optional<GeoLocation> destination,
        double distanceKm,
        boolean degraded) {

    /**
     * Compone el resumen. La distancia se calcula con las coordenadas de los
     * eventos (que siempre están presentes cuando hay eventos), no con las
     * direcciones resueltas (que pueden faltar). Se marca {@code degraded} cuando
     * alguna de las dos geocodificaciones no aportó ubicación.
     *
     * @param snapshot    fotografía de eventos del envío
     * @param origin      ubicación del primer evento (puede ser vacía)
     * @param destination ubicación del último evento (puede ser vacía)
     * @return el resumen de la ruta
     */
    public static RouteSummary of(ShipmentSnapshot snapshot,
                                  Optional<GeoLocation> origin,
                                  Optional<GeoLocation> destination) {
        double distanceKm = snapshot.firstEvent()
                .flatMap(first -> snapshot.lastEvent()
                        .map(last -> GeoDistance.haversineKm(
                                first.latitude(), first.longitude(),
                                last.latitude(), last.longitude())))
                .orElse(0.0);

        return new RouteSummary(
                snapshot.shipmentCode(),
                snapshot.totalEvents(),
                snapshot.firstEvent().map(TrackerEvent::occurredAt).orElse(null),
                snapshot.lastEvent().map(TrackerEvent::occurredAt).orElse(null),
                origin,
                destination,
                distanceKm,
                origin.isEmpty() || destination.isEmpty());
    }
}
