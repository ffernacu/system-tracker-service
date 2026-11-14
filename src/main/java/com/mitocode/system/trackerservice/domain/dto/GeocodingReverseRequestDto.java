package com.mitocode.system.trackerservice.domain.dto;

/**
 * Contrato de entrada (body JSON) para la geocodificación inversa por
 * coordenadas. Solo la infraestructura (principalmente {@code input/rest}) debe
 * referenciar este tipo.
 *
 * @param latitude  latitud en grados decimales (WGS84)
 * @param longitude longitud en grados decimales (WGS84)
 */
public record GeocodingReverseRequestDto(double latitude, double longitude) {
}
