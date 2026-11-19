package com.mitocode.system.trackerservice.infrastructure.output.persistence;

import com.mitocode.system.trackerservice.domain.model.PageResult;
import com.mitocode.system.trackerservice.domain.model.ShipmentSnapshot;
import com.mitocode.system.trackerservice.domain.model.TrackerEvent;
import com.mitocode.system.trackerservice.support.BasePersistenceTest;
import com.mitocode.system.trackerservice.support.TestFixtures;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class TrackerEventPersistenceAdapterTest extends BasePersistenceTest {

    @Inject
    TrackerEventPersistenceAdapter adapter;

    @Test
    @DisplayName("save persiste el evento y lo devuelve como modelo de dominio")
    void save_persistsAndReturnsDomainEvent() {
        TrackerEvent event = TestFixtures.trackerEvent(
                TestFixtures.SHIPMENT_CODE, -12.0464, -77.0428, TestFixtures.FIRST_OCCURRED_AT);

        TrackerEvent saved = awaitReactive(() -> adapter.save(event));

        assertEquals(event.id(), saved.id());
        assertEquals(event.shipmentCode(), saved.shipmentCode());
        assertEquals(event.latitude(), saved.latitude(), 0.0);
        assertEquals(event.longitude(), saved.longitude(), 0.0);
        assertEquals(event.formattedAddress(), saved.formattedAddress());
        assertEquals(event.street(), saved.street());
        assertEquals(event.city(), saved.city());
        assertEquals(event.postalCode(), saved.postalCode());
        assertEquals(event.country(), saved.country());
        assertEquals(event.occurredAt(), saved.occurredAt());

        Optional<TrackerEvent> found = awaitReactive(() -> adapter.findById(event.id()));
        assertTrue(found.isPresent());
        assertEquals(event.id(), found.get().id());
        assertEquals(event.formattedAddress(), found.get().formattedAddress());
    }

    @Test
    @DisplayName("findById devuelve vacio cuando el evento no existe")
    void findById_returnsEmpty_whenEventDoesNotExist() {
        assertTrue(awaitReactive(() -> adapter.findById(UUID.randomUUID())).isEmpty());
    }

    @Test
    @DisplayName("findAll devuelve los eventos del mas reciente al mas antiguo y paginados")
    void findAll_returnsEventsOrderedAndPaged() {
        TrackerEvent older = save(TestFixtures.SHIPMENT_CODE, 0.0, 0.0, TestFixtures.FIRST_OCCURRED_AT);
        TrackerEvent middle = save(TestFixtures.SHIPMENT_CODE, 0.0, 1.0, TestFixtures.SECOND_OCCURRED_AT);
        TrackerEvent newer = save(TestFixtures.SHIPMENT_CODE, 0.0, 2.0, TestFixtures.THIRD_OCCURRED_AT);

        PageResult<TrackerEvent> firstPage = awaitReactive(() -> adapter.findAll(1, 2));

        assertEquals(1, firstPage.page());
        assertEquals(2, firstPage.size());
        assertEquals(3, firstPage.totalElements());
        assertEquals(2, firstPage.totalPages());
        assertEquals(List.of(newer.id(), middle.id()), ids(firstPage));

        PageResult<TrackerEvent> secondPage = awaitReactive(() -> adapter.findAll(2, 2));

        assertEquals(2, secondPage.page());
        assertEquals(3, secondPage.totalElements());
        assertEquals(2, secondPage.totalPages());
        assertEquals(List.of(older.id()), ids(secondPage));
    }

    @Test
    @DisplayName("findRouteSnapshot devuelve total, primer y ultimo evento del envio")
    void findRouteSnapshot_returnsCountFirstAndLast() {
        TrackerEvent older = save(TestFixtures.SHIPMENT_CODE, 0.0, 0.0, TestFixtures.FIRST_OCCURRED_AT);
        save(TestFixtures.SHIPMENT_CODE, 0.0, 1.0, TestFixtures.SECOND_OCCURRED_AT);
        TrackerEvent newer = save(TestFixtures.SHIPMENT_CODE, 0.0, 2.0, TestFixtures.THIRD_OCCURRED_AT);

        ShipmentSnapshot snapshot = awaitReactive(
                () -> adapter.findRouteSnapshot(TestFixtures.SHIPMENT_CODE));

        assertEquals(TestFixtures.SHIPMENT_CODE, snapshot.shipmentCode());
        assertEquals(3, snapshot.totalEvents());
        assertTrue(snapshot.firstEvent().isPresent());
        assertTrue(snapshot.lastEvent().isPresent());
        assertEquals(older.id(), snapshot.firstEvent().orElseThrow().id());
        assertEquals(newer.id(), snapshot.lastEvent().orElseThrow().id());
        assertEquals(TestFixtures.FIRST_OCCURRED_AT, snapshot.firstEvent().orElseThrow().occurredAt());
        assertEquals(TestFixtures.THIRD_OCCURRED_AT, snapshot.lastEvent().orElseThrow().occurredAt());
    }

    /**
     * Guarda un evento y devuelve el resultado del adaptador.
     */
    private TrackerEvent save(UUID shipmentCode, double latitude, double longitude,
                              OffsetDateTime occurredAt) {
        return awaitReactive(() -> adapter.save(
                TestFixtures.trackerEvent(shipmentCode, latitude, longitude, occurredAt)));
    }

    /**
     * @param page pagina de dominio
     * @return los ids de los eventos en el orden devuelto
     */
    private static List<UUID> ids(PageResult<TrackerEvent> page) {
        return page.content().stream().map(TrackerEvent::id).toList();
    }
}