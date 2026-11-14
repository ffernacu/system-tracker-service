package com.mitocode.system.trackerservice.domain.dto;

/**
 * Contrato de entrada (body JSON) para la geocodificación directa por
 * dirección. Solo la infraestructura (principalmente {@code input/rest}) debe
 * referenciar este tipo.
 *
 * @param address dirección o lugar a buscar
 */
public record GeocodingSearchRequestDto(String address) {
}
