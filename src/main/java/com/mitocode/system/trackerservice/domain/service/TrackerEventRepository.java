package com.mitocode.system.trackerservice.domain.service;

import com.mitocode.system.trackerservice.domain.model.PageResult;
import com.mitocode.system.trackerservice.domain.model.TrackerEvent;
import io.smallrye.mutiny.Uni;

import java.util.Optional;
import java.util.UUID;

/**
 * Puerto de dominio (salida) para persistir y consultar eventos de tracking.
 * Las capas de dominio y aplicación dependen solo de esta abstracción; la
 * implementación concreta vive en {@code infrastructure/output/persistence}.
 */
public interface TrackerEventRepository {

    /**
     * Persiste un evento de tracking.
     *
     * @param event evento a guardar
     * @return el evento persistido
     */
    Uni<TrackerEvent> save(TrackerEvent event);

    /**
     * Busca un evento por su identificador.
     *
     * @param id identificador del evento
     * @return el evento encontrado o vacío si no existe
     */
    Uni<Optional<TrackerEvent>> findById(UUID id);

    /**
     * Recupera todos los eventos, del más reciente al más antiguo.
     *
     * @param page número de página (1-based)
     * @param size tamaño de página
     * @return la página de eventos
     */
    Uni<PageResult<TrackerEvent>> findAll(int page, int size);

    /**
     * Recupera el historial de eventos de un envío, del más reciente al más antiguo.
     *
     * @param shipmentCode código del envío
     * @param page         número de página (1-based)
     * @param size         tamaño de página
     * @return la página de eventos del envío
     */
    Uni<PageResult<TrackerEvent>> findByShipmentCode(UUID shipmentCode, int page, int size);
}
