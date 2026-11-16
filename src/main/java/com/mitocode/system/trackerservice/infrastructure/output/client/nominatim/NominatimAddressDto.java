package com.mitocode.system.trackerservice.infrastructure.output.client.nominatim;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Payload del proveedor con el desglose de la dirección de un lugar de
 * Nominatim (solo se rellena cuando se pide {@code addressdetails=1}). Vive en
 * infrastructure/output/client/nominatim porque es un detalle de la API externa.
 *
 * @param road        nombre de la vía
 * @param houseNumber número de la vía
 * @param city        ciudad
 * @param town        localidad (cuando Nominatim no devuelve {@code city})
 * @param village     aldea (cuando Nominatim no devuelve {@code city} ni {@code town})
 * @param postcode    código postal
 * @param country     país
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record NominatimAddressDto(
        @JsonProperty("road") String road,
        @JsonProperty("house_number") String houseNumber,
        @JsonProperty("city") String city,
        @JsonProperty("town") String town,
        @JsonProperty("village") String village,
        @JsonProperty("postcode") String postcode,
        @JsonProperty("country") String country) {

    /**
     * Compone la calle a partir de la vía y su número.
     *
     * @return {@code "road houseNumber"} o {@code null} si no hay vía
     */
    public String street() {
        if (road == null || road.isBlank()) {
            return null;
        }
        return houseNumber == null || houseNumber.isBlank() ? road : road + " " + houseNumber;
    }

    /**
     * Devuelve la primera localidad disponible.
     *
     * @return ciudad, localidad o aldea; {@code null} si ninguna está presente
     */
    public String locality() {
        if (city != null && !city.isBlank()) {
            return city;
        }
        if (town != null && !town.isBlank()) {
            return town;
        }
        return village == null || village.isBlank() ? null : village;
    }
}
