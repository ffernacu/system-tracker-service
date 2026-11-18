package com.mitocode.system.trackerservice.infrastructure.output.persistence.repository;

import com.mitocode.system.trackerservice.infrastructure.output.persistence.entity.TrackerEventEntity;

import io.quarkus.hibernate.reactive.panache.PanacheQuery;
import io.quarkus.hibernate.reactive.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.UUID;

/**
 * Repositorio Panache para {@link TrackerEventEntity}. Aporta el acceso a datos
 * (find, persist, count...) y las consultas propias de la tabla.
 * <p>
 * Devuelve {@link PanacheQuery} y no listas: así el adaptador decide la página y
 * puede pedir el total de elementos sin duplicar la consulta.
 */
@ApplicationScoped
public class TrackerEventPanacheRepository implements PanacheRepositoryBase<TrackerEventEntity, UUID> {

    /**
     * Todos los eventos, del más reciente al más antiguo.
     *
     * @return consulta sin paginar
     */
    public PanacheQuery<TrackerEventEntity> findAllOrderedByOccurredAt() {
        // Consulta JPQL; "order by" solo es válido como cláusula completa.
        return find("order by occurredAt desc");
    }

    /**
     * Eventos de un envío, del más reciente al más antiguo.
     *
     * @param shipmentCode código del envío
     * @return consulta sin paginar
     */
    public PanacheQuery<TrackerEventEntity> findByShipmentCode(UUID shipmentCode) {
        // Parámetro posicional (?1) para evitar inyección de SQL.
        return find("shipmentCode = ?1 order by occurredAt desc", shipmentCode);
    }

    /**
     * Eventos de un envío, del más antiguo al más reciente. Se usa para obtener el
     * primer evento del envío sin traer toda la lista.
     *
     * @param shipmentCode código del envío
     * @return consulta sin paginar, ordenada ascendente
     */
    public PanacheQuery<TrackerEventEntity> findByShipmentCodeOrderedAsc(UUID shipmentCode) {
        return find("shipmentCode = ?1 order by occurredAt asc", shipmentCode);
    }
}
