package com.mitocode.system.trackerservice.infrastructure.output.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Entidad JPA mapeada 1:1 con la tabla {@code tracker_events} creada por la
 * migración {@code V1__create_tracker_tables.sql}. Vive en infrastructure
 * porque es un detalle de persistencia: el dominio usa
 * {@link com.mitocode.system.trackerservice.domain.model.TrackerEvent}.
 */
@Entity
@Table(name = "tracker_events")
// Lombok: genera getters, setters y el constructor sin argumentos que JPA necesita.
@Getter
@Setter
@NoArgsConstructor
public class TrackerEventEntity {

    // El UUID lo asigna la capa de aplicación, no la base de datos.
    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "shipment_code", nullable = false)
    private UUID shipmentCode;

    @Column(name = "latitude", nullable = false)
    private double latitude;

    @Column(name = "longitude", nullable = false)
    private double longitude;

    @Column(name = "formatted_address", nullable = false, length = 512)
    private String formattedAddress;

    @Column(name = "street", length = 255)
    private String street;

    @Column(name = "city", length = 255)
    private String city;

    @Column(name = "postal_code", length = 64)
    private String postalCode;

    @Column(name = "country", length = 255)
    private String country;

    // OffsetDateTime conserva el desfase horario, equivalente al TIMESTAMPTZ del script.
    @Column(name = "occurred_at", nullable = false)
    private OffsetDateTime occurredAt;
}
