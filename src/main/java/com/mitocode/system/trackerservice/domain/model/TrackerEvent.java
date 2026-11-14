package com.mitocode.system.trackerservice.domain.model;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Modelo de dominio que representa un evento de tracking ya registrado:
 * las coordenadas reportadas por el envío más la dirección resuelta por
 * geocodificación inversa. Es un record sin anotaciones de framework ni
 * detalles de persistencia.
 *
 * @param id               identificador del evento
 * @param shipmentCode     código del envío al que pertenece el evento
 * @param latitude         latitud en grados decimales (WGS84)
 * @param longitude        longitud en grados decimales (WGS84)
 * @param formattedAddress dirección completa legible
 * @param street           calle y número (puede ser {@code null})
 * @param city             ciudad o localidad (puede ser {@code null})
 * @param postalCode       código postal (puede ser {@code null})
 * @param country          país (puede ser {@code null})
 * @param occurredAt       momento en que ocurrió el evento (UTC)
 */
public record TrackerEvent(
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
}
