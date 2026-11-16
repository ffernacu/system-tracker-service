package com.mitocode.system.trackerservice.infrastructure.output.persistence;

import com.mitocode.system.trackerservice.domain.model.PageResult;
import com.mitocode.system.trackerservice.domain.model.TrackerEvent;
import com.mitocode.system.trackerservice.domain.service.TrackerEventRepository;
import com.mitocode.system.trackerservice.infrastructure.output.persistence.entity.TrackerEventEntity;
import com.mitocode.system.trackerservice.infrastructure.output.persistence.repository.TrackerEventPanacheRepository;
import io.quarkus.hibernate.orm.panache.PanacheQuery;
import io.quarkus.panache.common.Page;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Adaptador de salida (infrastructure.output.persistence) que implementa el
 * puerto de dominio {@link TrackerEventRepository} sobre Panache. Traduce entre
 * la entidad JPA y el modelo de dominio en este límite.
 */
@ApplicationScoped
public class TrackerEventPersistenceAdapter implements TrackerEventRepository {

    private final TrackerEventPanacheRepository repository;

    @Inject
    public TrackerEventPersistenceAdapter(TrackerEventPanacheRepository repository) {
        this.repository = repository;
    }

    /**
     * Persiste el evento dentro de una transacción. La anotación está solo aquí
     * (y no en el caso de uso) para que la llamada HTTP a Nominatim quede fuera
     * de la transacción.
     *
     * @param event evento a guardar
     * @return el evento persistido
     */
    @Override
    @Transactional
    public TrackerEvent save(TrackerEvent event) {
        TrackerEventEntity entity = toEntity(event);
        repository.persist(entity);
        return toDomain(entity);
    }

    @Override
    public Optional<TrackerEvent> findById(UUID id) {
        return repository.findByIdOptional(id).map(TrackerEventPersistenceAdapter::toDomain);
    }

    @Override
    public PageResult<TrackerEvent> findAll(int page, int size) {
        return toPageResult(repository.findAllOrderedByOccurredAt(), page, size);
    }

    @Override
    public PageResult<TrackerEvent> findByShipmentCode(UUID shipmentCode, int page, int size) {
        return toPageResult(repository.findByShipmentCode(shipmentCode), page, size);
    }

    /**
     * Aplica la página a la consulta y arma el resultado de dominio.
     *
     * @param query consulta sin paginar
     * @param page  página solicitada (1-based)
     * @param size  tamaño de página
     * @return la página de eventos con su total
     */
    private static PageResult<TrackerEvent> toPageResult(PanacheQuery<TrackerEventEntity> query, int page, int size) {
        // Page.of es 0-based, de ahí el page - 1.
        PanacheQuery<TrackerEventEntity> paged = query.page(Page.of(page - 1, size));
        List<TrackerEvent> content = paged.list().stream()
                .map(TrackerEventPersistenceAdapter::toDomain)
                .toList();
        return new PageResult<>(content, page, size, paged.count());
    }

    /**
     * Convierte el modelo de dominio a la entidad JPA.
     *
     * @param event evento de dominio
     * @return la entidad equivalente
     */
    private static TrackerEventEntity toEntity(TrackerEvent event) {
        TrackerEventEntity entity = new TrackerEventEntity();
        entity.setId(event.id());
        entity.setShipmentCode(event.shipmentCode());
        entity.setLatitude(event.latitude());
        entity.setLongitude(event.longitude());
        entity.setFormattedAddress(event.formattedAddress());
        entity.setStreet(event.street());
        entity.setCity(event.city());
        entity.setPostalCode(event.postalCode());
        entity.setCountry(event.country());
        entity.setOccurredAt(event.occurredAt());
        return entity;
    }

    /**
     * Convierte la entidad JPA al modelo de dominio.
     *
     * @param entity entidad persistida
     * @return el evento de dominio equivalente
     */
    private static TrackerEvent toDomain(TrackerEventEntity entity) {
        return new TrackerEvent(
                entity.getId(),
                entity.getShipmentCode(),
                entity.getLatitude(),
                entity.getLongitude(),
                entity.getFormattedAddress(),
                entity.getStreet(),
                entity.getCity(),
                entity.getPostalCode(),
                entity.getCountry(),
                entity.getOccurredAt());
    }
}
