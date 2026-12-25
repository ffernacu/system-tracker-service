package com.mitocode.system.trackerservice.application;

import com.mitocode.system.trackerservice.domain.dto.GenericResponseDto;
import com.mitocode.system.trackerservice.domain.dto.TrackerEventResponseDto;
import com.mitocode.system.trackerservice.domain.model.GeoLocation;
import com.mitocode.system.trackerservice.domain.model.PageResult;
import com.mitocode.system.trackerservice.domain.model.TrackerEvent;
import com.mitocode.system.trackerservice.domain.service.GeocodingService;
import com.mitocode.system.trackerservice.domain.service.TrackerEventRepository;
import com.mitocode.system.trackerservice.domain.service.TrackerMetrics;
import com.mitocode.system.trackerservice.support.TestFixtures;
import io.smallrye.mutiny.Uni;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Tests unitarios de {@link TrackerEventUseCase}. Los dos puertos se mockean:
 * el caso de uso debe encadenar geocodificacion y persistencia, mapear el
 * dominio al DTO y calcular la paginacion sin depender de Quarkus ni de la base
 * de datos.
 */
@ExtendWith(MockitoExtension.class)
class TrackerEventUseCaseTest {

    private static final double LATITUDE = -12.0464;
    private static final double LONGITUDE = -77.0428;

    @Mock
    private GeocodingService geocodingService;

    @Mock
    private TrackerEventRepository trackerEventRepository;

    private TrackerEventUseCase useCase;

    @Mock
    private TrackerMetrics metrics;

    @BeforeEach
    void setUp() {
        useCase = new TrackerEventUseCase(geocodingService, trackerEventRepository, metrics);
    }

    @Test
    @DisplayName("register persiste y devuelve 201 cuando la geocodificacion resuelve la direccion")
    void register_persistsAndReturnsCreated_whenGeocodingResolvesLocation() {
        GeoLocation location = TestFixtures.geoLocation();
        when(geocodingService.reverse(LATITUDE, LONGITUDE))
                .thenReturn(Uni.createFrom().item(Optional.of(location)));

        when(trackerEventRepository.save(any(TrackerEvent.class)))
                .thenAnswer(invocation -> Uni.createFrom().item(invocation.<TrackerEvent>getArgument(0)));

        GenericResponseDto<TrackerEventResponseDto> response = useCase
                .register(TestFixtures.SHIPMENT_CODE, LATITUDE, LONGITUDE)
                .await().indefinitely()
                .orElseThrow();

        assertEquals(201, response.statusCode().intValue());
        assertEquals(TestFixtures.SHIPMENT_CODE, response.data().shipmentCode());
        assertEquals(LATITUDE, response.data().latitude(), 0.0);
        assertEquals(LONGITUDE, response.data().longitude(), 0.0);
        assertEquals(location.displayName(), response.data().formattedAddress());
        assertEquals(location.street(), response.data().street());
        assertEquals(location.city(), response.data().city());
        assertEquals(location.postalCode(), response.data().postalCode());
        assertEquals(location.country(), response.data().country());
        assertNotNull(response.data().occurredAt());

        ArgumentCaptor<TrackerEvent> captor = ArgumentCaptor.forClass(TrackerEvent.class);
        verify(trackerEventRepository).save(captor.capture());
        TrackerEvent persisted = captor.getValue();
        assertNotNull(persisted.id());
        assertEquals(TestFixtures.SHIPMENT_CODE, persisted.shipmentCode());
        assertEquals(LATITUDE, persisted.latitude(), 0.0);
        assertEquals(LONGITUDE, persisted.longitude(), 0.0);
        assertEquals(location.displayName(), persisted.formattedAddress());

        verify(metrics).eventRegistered();
    }

    @Test
    @DisplayName("register devuelve vacio y no persiste cuando no hay resultado de geocodificacion")
    void register_returnsEmptyAndDoesNotPersist_whenGeocodingFindsNothing() {
        when(geocodingService.reverse(LATITUDE, LONGITUDE))
                .thenReturn(Uni.createFrom().item(Optional.empty()));

        assertTrue(useCase.register(TestFixtures.SHIPMENT_CODE, LATITUDE, LONGITUDE)
                .await().indefinitely()
                .isEmpty());

        verify(trackerEventRepository, never()).save(any(TrackerEvent.class));
        verify(metrics).eventRegistrationFailed(TrackerMetrics.REASON_GEOCODING_NOT_FOUND);
    }

    @Test
    @DisplayName("register propaga el fallo del puerto de geocodificacion y no persiste")
    void register_propagatesFailure_whenGeocodingFails() {
        when(geocodingService.reverse(LATITUDE, LONGITUDE))
                .thenReturn(Uni.createFrom().failure(new IllegalStateException("geocoding down")));

        assertThrows(IllegalStateException.class,
                () -> useCase.register(TestFixtures.SHIPMENT_CODE, LATITUDE, LONGITUDE)
                        .await().indefinitely());

        verifyNoInteractions(trackerEventRepository);
        verify(metrics).eventRegistrationFailed(TrackerMetrics.REASON_ERROR);
    }

    @Test
    @DisplayName("findById devuelve 200 con el evento cuando existe")
    void findById_returnsOkResponse_whenEventExists() {
        TrackerEvent event = TestFixtures.trackerEvent(
                TestFixtures.SHIPMENT_CODE, LATITUDE, LONGITUDE, TestFixtures.FIRST_OCCURRED_AT);
        when(trackerEventRepository.findById(event.id()))
                .thenReturn(Uni.createFrom().item(Optional.of(event)));

        GenericResponseDto<TrackerEventResponseDto> response = useCase.findById(event.id())
                .await().indefinitely()
                .orElseThrow();

        assertEquals(200, response.statusCode().intValue());
        assertEquals(event.id(), response.data().id());
        assertEquals(event.formattedAddress(), response.data().formattedAddress());
    }

    @Test
    @DisplayName("findById devuelve vacio cuando el evento no existe")
    void findById_returnsEmpty_whenEventDoesNotExist() {
        UUID id = UUID.randomUUID();
        when(trackerEventRepository.findById(id))
                .thenReturn(Uni.createFrom().item(Optional.empty()));

        assertTrue(useCase.findById(id).await().indefinitely().isEmpty());
    }

    @Test
    @DisplayName("findAll mapea la pagina y calcula los totales")
    void findAll_mapsPageAndPaginationTotals() {
        TrackerEvent first = TestFixtures.trackerEvent(
                TestFixtures.SHIPMENT_CODE, LATITUDE, LONGITUDE, TestFixtures.FIRST_OCCURRED_AT);
        TrackerEvent second = TestFixtures.trackerEvent(
                TestFixtures.SHIPMENT_CODE, LATITUDE, LONGITUDE, TestFixtures.SECOND_OCCURRED_AT);

        PageResult<TrackerEvent> page = new PageResult<>(List.of(first, second), 2, 10, 25);
        when(trackerEventRepository.findAll(2, 10)).thenReturn(Uni.createFrom().item(page));

        GenericResponseDto<List<TrackerEventResponseDto>> response =
                useCase.findAll(2, 10).await().indefinitely();

        assertEquals(200, response.statusCode().intValue());
        assertEquals(2, response.currentPage().intValue());
        assertEquals(3, response.totalPages().intValue());
        assertEquals(25, response.totalElements().intValue());
        assertEquals(2, response.data().size());
        assertEquals(first.id(), response.data().get(0).id());
        assertEquals(second.id(), response.data().get(1).id());
    }

    @Test
    @DisplayName("findAll con pagina vacia devuelve totalPages 0")
    void findAll_returnsZeroPages_whenPageIsEmpty() {
        PageResult<TrackerEvent> page = new PageResult<>(List.of(), 1, 10, 0);
        when(trackerEventRepository.findAll(1, 10)).thenReturn(Uni.createFrom().item(page));

        GenericResponseDto<List<TrackerEventResponseDto>> response =
                useCase.findAll(1, 10).await().indefinitely();

        assertEquals(200, response.statusCode().intValue());
        assertEquals(1, response.currentPage().intValue());
        assertEquals(0, response.totalPages().intValue());
        assertEquals(0, response.totalElements().intValue());
        assertTrue(response.data().isEmpty());
    }

    @Test
    @DisplayName("findByShipmentCode filtra y pagina los eventos del envio")
    void findByShipmentCode_mapsFilteredPage() {
        TrackerEvent event = TestFixtures.trackerEvent(
                TestFixtures.SHIPMENT_CODE, LATITUDE, LONGITUDE, TestFixtures.FIRST_OCCURRED_AT);
        PageResult<TrackerEvent> page = new PageResult<>(List.of(event), 1, 5, 1);
        when(trackerEventRepository.findByShipmentCode(TestFixtures.SHIPMENT_CODE, 1, 5))
                .thenReturn(Uni.createFrom().item(page));

        GenericResponseDto<List<TrackerEventResponseDto>> response =
                useCase.findByShipmentCode(TestFixtures.SHIPMENT_CODE, 1, 5).await().indefinitely();

        assertEquals(200, response.statusCode().intValue());
        assertEquals(1, response.currentPage().intValue());
        assertEquals(1, response.totalPages().intValue());
        assertEquals(1, response.totalElements().intValue());
        assertEquals(event.id(), response.data().get(0).id());
        assertFalse(response.data().isEmpty());
    }

}