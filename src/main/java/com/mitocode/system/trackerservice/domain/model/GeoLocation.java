package com.mitocode.system.trackerservice.domain.model;

/**
 * Objeto de valor de dominio que representa una ubicación geocodificada:
 * coordenadas, una etiqueta legible y el desglose de la dirección. Sin
 * anotaciones de framework ni campos específicos de proveedor.
 *
 * @param latitude    latitud en grados decimales (WGS84)
 * @param longitude   longitud en grados decimales (WGS84)
 * @param displayName descripción legible devuelta por el proveedor
 * @param street      calle y número (puede ser {@code null})
 * @param city        ciudad o localidad (puede ser {@code null})
 * @param postalCode  código postal (puede ser {@code null})
 * @param country     país (puede ser {@code null})
 */
public record GeoLocation(
        double latitude,
        double longitude,
        String displayName,
        String street,
        String city,
        String postalCode,
        String country) {
}
