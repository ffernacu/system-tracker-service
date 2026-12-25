package com.mitocode.system.trackerservice.infrastructure.output.persistence;

import com.mitocode.system.trackerservice.domain.model.PageResult;
import com.mitocode.system.trackerservice.domain.model.ShipmentSnapshot;
import com.mitocode.system.trackerservice.domain.model.TrackerEvent;
import com.mitocode.system.trackerservice.domain.service.TrackerEventRepository;
import com.mitocode.system.trackerservice.domain.service.TrackerMetrics;
import com.mitocode.system.trackerservice.infrastructure.output.persistence.entity.TrackerEventEntity;
import com.mitocode.system.trackerservice.infrastructure.output.persistence.repository.TrackerEventPanacheRepository;
import io.quarkus.hibernate.reactive.panache.PanacheQuery;
import io.quarkus.hibernate.reactive.panache.common.WithSession;
import io.quarkus.hibernate.reactive.panache.common.WithTransaction;
import io.quarkus.panache.common.Page;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Adaptador de salida (infrastructure.output.persistence) que implementa el
 * puerto de dominio {@link TrackerEventRepository} sobre Panache. Traduce entre
 * la entidad JPA y el modelo de dominio en este límite.
 */
@ApplicationScoped
public class TrackerEventPersistenceAdapter implements TrackerEventRepository {

    private static final String OP_SAVE = "save";
    private static final String OP_FIND_BY_ID = "find_by_id";
    private static final String OP_FIND_ALL = "find_all";
    private static final String OP_FIND_BY_SHIPMENT = "find_by_shipment";
    private static final String OP_ROUTE_SNAPSHOT = "route_snapshot";

    private final TrackerEventPanacheRepository repository;

    private final TrackerMetrics metrics;

    @Inject
    public TrackerEventPersistenceAdapter(TrackerEventPanacheRepository repository, TrackerMetrics metrics) {
        this.repository = repository;
        this.metrics = metrics;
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
    @WithTransaction
    public Uni<TrackerEvent> save(TrackerEvent event) {

        return timed(OP_SAVE, () -> {
            TrackerEventEntity entity = toEntity(event);
            return repository.persist(entity).map(entity1 -> toDomain(entity1));
        });

    }

    @WithSession
    @Override
    public Uni<Optional<TrackerEvent>> findById(UUID id) {

        // En Panache reactivo findById emite null cuando no existe: se envuelve en Optional.
        return timed(OP_FIND_BY_ID, () -> repository.findById(id)
                .map(entity -> Optional.ofNullable(entity).map(entity1 -> toDomain(entity1))));

    }

    @WithSession
    @Override
    public Uni<PageResult<TrackerEvent>> findAll(int page, int size) {

        return timed(OP_FIND_ALL, () -> toPageResult(repository.findAllOrderedByOccurredAt(), page, size));
    }

    @WithSession
    @Override
    public Uni<PageResult<TrackerEvent>> findByShipmentCode(UUID shipmentCode, int page, int size) {
        return timed(OP_FIND_BY_SHIPMENT, () -> toPageResult(repository.findByShipmentCode(shipmentCode), page, size));
    }

    /**
     * Arma la fotografía del envío dentro de una única sesión: el total, el primer
     * evento y el último. Las tres consultas se encadenan (no se combinan con
     * {@code Uni.combine()}) porque comparten la misma sesión/transacción.
     */
    @Override
    @WithSession
    public Uni<ShipmentSnapshot> findRouteSnapshot(UUID shipmentCode) {

        PanacheQuery<TrackerEventEntity> ascending = repository.findByShipmentCodeOrderedAsc(shipmentCode);

        return ascending.count()
                .chain(total -> ascending.firstResult()
                        .chain(first -> repository.findByShipmentCode(shipmentCode).firstResult()
                                .map(last -> new ShipmentSnapshot(
                                        shipmentCode,
                                        total,
                                        Optional.ofNullable(first).map(TrackerEventPersistenceAdapter::toDomain),
                                        Optional.ofNullable(last).map(TrackerEventPersistenceAdapter::toDomain)
                                ))
                        ));
    }

    /**
     * chain: Convierte de forma asíncrona una consulta de Panache en un resultado paginado del dominio.
     * <p>
     * Utiliza {@code chain} para ejecutar de manera secuencial y no bloqueante la
     * obtención de los registros y el cálculo del total, unificándolos en un solo objeto.
     * </p>
     *
     * @param query Consulta base sin paginar.
     * @param page  Número de página solicitada (1-based).
     * @param size  Límite de elementos por página.
     * @return Un {@link Uni} con la lista de dominio y la metadata de paginación.
     */
    private static  Uni<PageResult<TrackerEvent>> toPageResult(PanacheQuery<TrackerEventEntity> query, int page, int size) {
        // Page.of es 0-based, de ahí el page - 1.
        PanacheQuery<TrackerEventEntity> paged = query.page(Page.of(page - 1, size));

        return paged
                .list()
                .chain(content -> paged.count().map(total -> new PageResult<>(
                                content.stream().map(TrackerEventPersistenceAdapter::toDomain).toList(),
                                page,
                                size,
                                total
                        ))
                );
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

    /**
     * Mide la operación desde que se suscribe hasta que emite o falla. El
     * cronómetro arranca dentro de {@code deferred} porque {@link Uni} es lazy;
     * si se arrancara al ensamblar se mediría la construcción de la cadena.
     * <p>
     * La medición no incluye el commit de {@code @WithTransaction}: el
     * interceptor cierra la transacción después de que el {@link Uni} emite.
     */
    private <T> Uni<T> timed(String operation, Supplier<Uni<T>> operationCall) {
        return Uni.createFrom().deferred(() -> {
            long startNanos = System.nanoTime();
            return operationCall.get()
                    .onItemOrFailure().invoke((result, failure) ->
                            metrics.persistenceOperationCompleted(operation, failure == null,
                                    Duration.ofNanos(System.nanoTime() - startNanos)));
        });
    }
}
