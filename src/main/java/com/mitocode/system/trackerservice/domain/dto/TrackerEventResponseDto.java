package com.mitocode.system.trackerservice.domain.dto;

import com.mitocode.system.trackerservice.domain.model.TrackerEvent;
import io.quarkus.runtime.annotations.RegisterForReflection;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Contrato de salida con los datos de un evento de tracking ya persistido.
 * Solo la infraestructura (principalmente {@code input/rest}) debe referenciar
 * este tipo; el modelo de dominio {@link TrackerEvent} nunca se expone hacia
 * afuera.
 *
 * @param id               identificador del evento
 * @param shipmentCode     código del envío asociado
 * @param latitude         latitud en grados decimales (WGS84)
 * @param longitude        longitud en grados decimales (WGS84)
 * @param formattedAddress dirección completa legible
 * @param street           calle y número
 * @param city             ciudad o localidad
 * @param postalCode       código postal
 * @param country          país
 * @param occurredAt       momento en que ocurrió el evento (UTC)
 */
// @RegisterForReflection: registra el tipo para reflexión en build-time. Necesario
// porque el recurso devuelve Response, así que Quarkus no infiere el tipo a
// serializar; sin esto, la imagen nativa falla al serializar el DTO a JSON.
@RegisterForReflection
public record TrackerEventResponseDto(
        UUID id,
        UUID shipmentCode,
        double latitude,
        double longitude,
        String formattedAddress,
        String street,
        String city,
        String postalCode,
        String country,
        OffsetDateTime occurredAt) {

    /**
     * Crea el DTO a partir del modelo de dominio.
     *
     * @param event evento de dominio
     * @return el DTO equivalente
     */
    public static TrackerEventResponseDto from(TrackerEvent event) {
        return new TrackerEventResponseDto(
                event.id(),
                event.shipmentCode(),
                event.latitude(),
                event.longitude(),
                event.formattedAddress(),
                event.street(),
                event.city(),
                event.postalCode(),
                event.country(),
                event.occurredAt());
    }
}
