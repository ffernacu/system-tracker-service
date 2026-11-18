package com.mitocode.system.trackerservice.domain.model;

import java.util.Optional;
import java.util.UUID;

/**
 * Fotografía de los eventos de un envío pensada para armar un resumen sin traer
 * todos los registros: el total, el primer evento y el último.
 * <p>
 * Es un read model de dominio: lo devuelve el puerto de persistencia y lo consume
 * el caso de uso, que a partir de él compone la respuesta. Vive en {@code domain}
 * porque describe el negocio, no la base de datos.
 *
 * @param shipmentCode código del envío
 * @param totalEvents  número total de eventos del envío
 * @param firstEvent   evento más antiguo; vacío si el envío no tiene eventos
 * @param lastEvent    evento más reciente; vacío si el envío no tiene eventos
 */
public record ShipmentSnapshot(
        UUID shipmentCode,
        long totalEvents,
        Optional<TrackerEvent> firstEvent,
        Optional<TrackerEvent> lastEvent) {
}
