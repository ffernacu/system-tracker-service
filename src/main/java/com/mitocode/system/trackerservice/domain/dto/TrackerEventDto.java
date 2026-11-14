package com.mitocode.system.trackerservice.domain.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.hibernate.validator.constraints.UUID;

/**
 * Contrato expuesto por la API REST de entrada para registrar un evento de
 * tracking. Solo la infraestructura (principalmente {@code input/rest}) debe
 * referenciar este tipo; los modelos de dominio nunca se exponen hacia afuera.
 *
 * @param shipmentCode código del envío asociado, como cadena UUID
 * @param latitude     latitud en grados decimales (WGS84)
 * @param longitude    longitud en grados decimales (WGS84)
 */
public record TrackerEventDto(
        // @JsonProperty: el JSON de entrada usa snake_case ("shipment_code");
        // el componente Java mantiene la convención camelCase.
        @JsonProperty("shipment_code")
        @NotBlank(message = "Field 'shipment_code' must not be blank")
        @UUID(message = "Field 'shipment_code' must be a valid UUID")
        String shipmentCode,

        // Double (no double) para que un campo ausente sea null y falle @NotNull
        // en lugar de tomar el valor por defecto 0.0.
        @NotNull(message = "Field 'latitude' is required")
        @DecimalMin(value = "-90.0", message = "Field 'latitude' must be greater than or equal to -90")
        @DecimalMax(value = "90.0", message = "Field 'latitude' must be less than or equal to 90")
        Double latitude,

        @NotNull(message = "Field 'longitude' is required")
        @DecimalMin(value = "-180.0", message = "Field 'longitude' must be greater than or equal to -180")
        @DecimalMax(value = "180.0", message = "Field 'longitude' must be less than or equal to 180")
        Double longitude) {
}
