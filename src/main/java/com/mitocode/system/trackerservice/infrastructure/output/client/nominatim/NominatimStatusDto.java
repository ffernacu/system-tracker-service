package com.mitocode.system.trackerservice.infrastructure.output.client.nominatim;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Payload del endpoint {@code /status} de Nominatim. Se usa solo para el health
 * check: {@code status=0} significa que el proveedor está operativo. Vive en
 * infrastructure porque es un detalle de la API externa, no un contrato nuestro.
 *
 * @param status  código de estado del proveedor ({@code 0} = OK)
 * @param message descripción legible del estado
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record NominatimStatusDto(
        @JsonProperty("status") Integer status,
        @JsonProperty("message") String message) {
}
