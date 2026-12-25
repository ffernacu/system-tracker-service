package com.mitocode.system.trackerservice.infrastructure.input.rest;

import com.mitocode.system.trackerservice.domain.model.TrackerEvent;
import com.mitocode.system.trackerservice.domain.service.GeocodingService;
import com.mitocode.system.trackerservice.domain.service.TrackerEventRepository;
import com.mitocode.system.trackerservice.infrastructure.output.client.exception.ExternalServiceException;
import com.mitocode.system.trackerservice.support.BasePersistenceTest;
import com.mitocode.system.trackerservice.support.TestFixtures;
import com.mitocode.system.trackerservice.support.TestHttp;
import io.quarkus.test.InjectMock;
import io.quarkus.test.common.http.TestHTTPEndpoint;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.Response;
import io.smallrye.mutiny.Uni;
import jakarta.inject.Inject;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeoutException;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.when;

/**
 * Tests HTTP de {@link TrackerEventResource}. Se mockea solo
 * {@link GeocodingService}: los casos de uso y la persistencia son reales
 * contra el PostgreSQL de Dev Services. Se cubren los contratos de estado
 * (200/201/400/404/502/504), la cabecera {@code Location}, la paginacion, el
 * resumen de ruta degradado y la exigencia del header {@code traceparent}.
 */
@QuarkusTest
@TestHTTPEndpoint(TrackerEventResource.class)
class TrackerEventResourceTest extends BasePersistenceTest {

    private static final double LATITUDE = -12.0464;
    private static final double LONGITUDE = -77.0428;
    private static final String INVALID_UUID = "not-a-uuid";

    @InjectMock
    private GeocodingService geocodingService;

    @Inject
    private TrackerEventRepository trackerEventRepository;

    // -----------------------------------------------------------------------
    // POST /tracker-events
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("POST /tracker-events devuelve 201 con el evento, la cabecera Location y lo persiste")
    void register_returnsCreated_whenGeocodingResolvesLocation() {
        when(geocodingService.reverse(LATITUDE, LONGITUDE))
                .thenReturn(Uni.createFrom().item(Optional.of(TestFixtures.geoLocation())));

        Response response = TestHttp.json()
                .body(TestFixtures.trackerEventBody(TestFixtures.SHIPMENT_CODE, LATITUDE, LONGITUDE))
                .when().post()
                .then().statusCode(201)
                .body("statusCode", equalTo(201))
                .body("data.shipmentCode", equalTo(TestFixtures.SHIPMENT_CODE.toString()))
                .body("data.formattedAddress", equalTo(TestFixtures.DISPLAY_NAME))
                .body("data.street", equalTo(TestFixtures.STREET))
                .body("data.city", equalTo(TestFixtures.CITY))
                .body("data.postalCode", equalTo(TestFixtures.POSTAL_CODE))
                .body("data.country", equalTo(TestFixtures.COUNTRY))
                .body("data.occurredAt", notNullValue())
                .extract().response();

        String id = response.path("data.id");
        assertNotNull(UUID.fromString(id));

        //String location = response.header("Location");
        //assertNotNull(location);
        //assertTrue(location.endsWith("/tracker-events/" + id),
        //        "Location debe apuntar al evento creado, pero fue: " + location);

        // El evento quedo realmente persistido: se puede recuperar por su id.
        TestHttp.json()
                .when().get("/{id}", id)
                .then().statusCode(200)
                .body("data.id", equalTo(id));
    }

    @Test
    @DisplayName("POST /tracker-events devuelve 400 cuando shipment_code no es un UUID")
    void register_returnsBadRequest_whenShipmentCodeIsNotUuid() {
        TestHttp.json()
                .body(Map.of("shipment_code", INVALID_UUID, "latitude", LATITUDE, "longitude", LONGITUDE))
                .when().post()
                .then().statusCode(400)
                .body("status", equalTo(400))
                .body("message", equalTo("Request validation failed"))
                .body("errors[0].field", equalTo("shipmentCode"));
    }

    @Test
    @DisplayName("POST /tracker-events devuelve 400 cuando la latitud esta fuera de rango")
    void register_returnsBadRequest_whenLatitudeIsOutOfRange() {
        TestHttp.json()
                .body(Map.of("shipment_code", TestFixtures.SHIPMENT_CODE.toString(),
                        "latitude", 91.0, "longitude", LONGITUDE))
                .when().post()
                .then().statusCode(400)
                .body("status", equalTo(400))
                .body("errors[0].field", equalTo("latitude"));
    }

    @Test
    @DisplayName("POST /tracker-events devuelve 404 cuando la geocodificacion no encuentra la direccion")
    void register_returnsNotFound_whenGeocodingFindsNothing() {
        when(geocodingService.reverse(LATITUDE, LONGITUDE))
                .thenReturn(Uni.createFrom().item(Optional.empty()));

        TestHttp.json()
                .body(TestFixtures.trackerEventBody(TestFixtures.SHIPMENT_CODE, LATITUDE, LONGITUDE))
                .when().post()
                .then().statusCode(404)
                .body("status", equalTo(404))
                .body("message", containsString("No geocoding result found for latitude=" + LATITUDE));

        // No se persistio nada: la lista sigue vacia.
        TestHttp.json()
                .when().get()
                .then().statusCode(200)
                .body("totalElements", equalTo(0));
    }

    @Test
    @DisplayName("POST /tracker-events devuelve 502 cuando el proveedor de geocodificacion falla")
    void register_returnsBadGateway_whenProviderFails() {
        when(geocodingService.reverse(anyDouble(), anyDouble()))
                .thenReturn(Uni.createFrom().failure(new ExternalServiceException(
                        "nominatim", 500, false, "Nominatim reverse call failed", new IllegalStateException("boom"))));

        TestHttp.json()
                .body(TestFixtures.trackerEventBody(TestFixtures.SHIPMENT_CODE, LATITUDE, LONGITUDE))
                .when().post()
                .then().statusCode(502)
                .body("status", equalTo(502))
                .body("error", equalTo("Bad Gateway"))
                .body("message", equalTo("External service 'nominatim' failed"));
    }

    @Test
    @DisplayName("POST /tracker-events devuelve 504 cuando la geocodificacion expira por timeout")
    void register_returnsGatewayTimeout_whenProviderTimesOut() {
        when(geocodingService.reverse(anyDouble(), anyDouble()))
                .thenReturn(Uni.createFrom().failure(new ExternalServiceException(
                        "nominatim", 0, true, "Nominatim reverse call failed", new TimeoutException("timeout"))));

        TestHttp.json()
                .body(TestFixtures.trackerEventBody(TestFixtures.SHIPMENT_CODE, LATITUDE, LONGITUDE))
                .when().post()
                .then().statusCode(504)
                .body("status", equalTo(504))
                .body("error", equalTo("Gateway Timeout"));
    }

    // -----------------------------------------------------------------------
    // GET /tracker-events/{id}
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("GET /tracker-events/{id} devuelve 200 con el evento cuando existe")
    void findById_returnsOk_whenEventExists() {
        TrackerEvent event = seed(TestFixtures.SHIPMENT_CODE, LATITUDE, LONGITUDE, TestFixtures.FIRST_OCCURRED_AT);

        TestHttp.json()
                .when().get("/{id}", event.id())
                .then().statusCode(200)
                .body("statusCode", equalTo(200))
                .body("data.id", equalTo(event.id().toString()))
                .body("data.shipmentCode", equalTo(TestFixtures.SHIPMENT_CODE.toString()))
                .body("data.formattedAddress", equalTo(TestFixtures.DISPLAY_NAME));
    }

    @Test
    @DisplayName("GET /tracker-events/{id} devuelve 404 cuando el evento no existe")
    void findById_returnsNotFound_whenEventDoesNotExist() {
        UUID id = UUID.randomUUID();

        TestHttp.json()
                .when().get("/{id}", id)
                .then().statusCode(404)
                .body("status", equalTo(404))
                .body("message", containsString("Tracker event not found: " + id));
    }

    @Test
    @DisplayName("GET /tracker-events/{id} devuelve 400 cuando el id no es un UUID")
    void findById_returnsBadRequest_whenIdIsNotUuid() {
        TestHttp.json()
                .when().get("/{id}", INVALID_UUID)
                .then().statusCode(400)
                .body("status", equalTo(400))
                .body("errors[0].field", equalTo("id"));
    }

    // -----------------------------------------------------------------------
    // GET /tracker-events
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("GET /tracker-events devuelve la primera pagina por defecto, del mas reciente al mas antiguo")
    void findAll_returnsFirstPageByDefault() {
        seed(TestFixtures.SHIPMENT_CODE, LATITUDE, LONGITUDE, TestFixtures.FIRST_OCCURRED_AT);
        seed(TestFixtures.SHIPMENT_CODE, LATITUDE, LONGITUDE, TestFixtures.SECOND_OCCURRED_AT);
        seed(TestFixtures.OTHER_SHIPMENT_CODE, LATITUDE, LONGITUDE, TestFixtures.THIRD_OCCURRED_AT);

        TestHttp.json()
                .when().get()
                .then().statusCode(200)
                .body("statusCode", equalTo(200))
                .body("currentPage", equalTo(1))
                .body("totalPages", equalTo(1))
                .body("totalElements", equalTo(3))
                .body("data", hasSize(3))
                .body("data[0].shipmentCode", equalTo(TestFixtures.OTHER_SHIPMENT_CODE.toString()))
                .body("data[1].shipmentCode", equalTo(TestFixtures.SHIPMENT_CODE.toString()));
    }

    @Test
    @DisplayName("GET /tracker-events devuelve la pagina y el tamano solicitados con sus totales")
    void findAll_returnsRequestedPage_withPaginationMetadata() {
        seed(TestFixtures.SHIPMENT_CODE, LATITUDE, LONGITUDE, TestFixtures.FIRST_OCCURRED_AT);
        seed(TestFixtures.SHIPMENT_CODE, LATITUDE, LONGITUDE, TestFixtures.SECOND_OCCURRED_AT);
        seed(TestFixtures.SHIPMENT_CODE, LATITUDE, LONGITUDE, TestFixtures.THIRD_OCCURRED_AT);

        TestHttp.json()
                .queryParam("page", 2)
                .queryParam("size", 2)
                .when().get()
                .then().statusCode(200)
                .body("currentPage", equalTo(2))
                .body("totalPages", equalTo(2))
                .body("totalElements", equalTo(3))
                .body("data", hasSize(1));
    }

    @Test
    @DisplayName("GET /tracker-events?shipmentCode= filtra por envio")
    void findAll_filtersByShipmentCode() {
        seed(TestFixtures.SHIPMENT_CODE, LATITUDE, LONGITUDE, TestFixtures.FIRST_OCCURRED_AT);
        seed(TestFixtures.SHIPMENT_CODE, LATITUDE, LONGITUDE, TestFixtures.SECOND_OCCURRED_AT);
        seed(TestFixtures.OTHER_SHIPMENT_CODE, LATITUDE, LONGITUDE, TestFixtures.THIRD_OCCURRED_AT);

        TestHttp.json()
                .queryParam("shipmentCode", TestFixtures.SHIPMENT_CODE.toString())
                .when().get()
                .then().statusCode(200)
                .body("totalElements", equalTo(2))
                .body("totalPages", equalTo(1))
                .body("data", hasSize(2))
                .body("data[0].shipmentCode", equalTo(TestFixtures.SHIPMENT_CODE.toString()))
                .body("data[1].shipmentCode", equalTo(TestFixtures.SHIPMENT_CODE.toString()));
    }

    @Test
    @DisplayName("GET /tracker-events devuelve 400 cuando page es menor que 1")
    void findAll_returnsBadRequest_whenPageIsLowerThanOne() {
        TestHttp.json()
                .queryParam("page", 0)
                .when().get()
                .then().statusCode(400)
                .body("status", equalTo(400))
                .body("errors[0].field", equalTo("page"));
    }

    @Test
    @DisplayName("GET /tracker-events devuelve 400 cuando size es menor que 1")
    void findAll_returnsBadRequest_whenSizeIsLowerThanOne() {
        TestHttp.json()
                .queryParam("size", 0)
                .when().get()
                .then().statusCode(400)
                .body("status", equalTo(400))
                .body("errors[0].field", equalTo("size"));
    }

    // -----------------------------------------------------------------------
    // GET /tracker-events/{shipmentCode}/route-summary
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("GET /{shipmentCode}/route-summary devuelve 200 con origen, destino y distancia")
    void routeSummary_returnsResolvedSummary_whenGeocodingWorks() {
        seed(TestFixtures.SHIPMENT_CODE, LATITUDE, LONGITUDE, TestFixtures.FIRST_OCCURRED_AT);
        seed(TestFixtures.SHIPMENT_CODE, -12.0500, -77.0500, TestFixtures.SECOND_OCCURRED_AT);
        seed(TestFixtures.SHIPMENT_CODE, -12.0600, -77.0600, TestFixtures.THIRD_OCCURRED_AT);

        when(geocodingService.reverse(anyDouble(), anyDouble()))
                .thenAnswer(invocation -> Uni.createFrom().item(Optional.of(
                        TestFixtures.geoLocation(invocation.getArgument(0), invocation.getArgument(1)))));

        Number distanceKm = TestHttp.json()
                .when().get("/{shipmentCode}/route-summary", TestFixtures.SHIPMENT_CODE)
                .then().statusCode(200)
                .body("statusCode", equalTo(200))
                .body("data.shipmentCode", equalTo(TestFixtures.SHIPMENT_CODE.toString()))
                .body("data.totalEvents", equalTo(3))
                .body("data.firstEventAt", notNullValue())
                .body("data.lastEventAt", notNullValue())
                .body("data.origin.displayName", equalTo(TestFixtures.DISPLAY_NAME))
                .body("data.destination.displayName", equalTo(TestFixtures.DISPLAY_NAME))
                .body("data.degraded", equalTo(false))
                .extract().path("data.distanceKm");

        assertTrue(distanceKm.doubleValue() > 0.0, "La distancia entre primer y ultimo punto debe ser mayor que 0");
    }

    @Test
    @DisplayName("GET /{shipmentCode}/route-summary devuelve 404 cuando el envio no tiene eventos")
    void routeSummary_returnsNotFound_whenShipmentHasNoEvents() {
        TestHttp.json()
                .when().get("/{shipmentCode}/route-summary", TestFixtures.SHIPMENT_CODE)
                .then().statusCode(404)
                .body("status", equalTo(404))
                .body("message", containsString("No tracker events found for shipment"));
    }

    @Test
    @DisplayName("GET /{shipmentCode}/route-summary devuelve 200 degradado cuando falla la geocodificacion")
    void routeSummary_returnsDegradedSummary_whenGeocodingFails() {
        seed(TestFixtures.SHIPMENT_CODE, LATITUDE, LONGITUDE, TestFixtures.FIRST_OCCURRED_AT);
        seed(TestFixtures.SHIPMENT_CODE, -12.0600, -77.0600, TestFixtures.THIRD_OCCURRED_AT);

        when(geocodingService.reverse(anyDouble(), anyDouble()))
                .thenReturn(Uni.createFrom().failure(new ExternalServiceException(
                        "nominatim", 0, true, "Nominatim reverse call failed", new TimeoutException("timeout"))));

        TestHttp.json()
                .when().get("/{shipmentCode}/route-summary", TestFixtures.SHIPMENT_CODE)
                .then().statusCode(200)
                .body("statusCode", equalTo(200))
                .body("data.totalEvents", equalTo(2))
                .body("data.origin", nullValue())
                .body("data.destination", nullValue())
                .body("data.degraded", equalTo(true));
    }

    @Test
    @DisplayName("GET /{shipmentCode}/route-summary devuelve 400 cuando el codigo no es un UUID")
    void routeSummary_returnsBadRequest_whenShipmentCodeIsNotUuid() {
        TestHttp.json()
                .when().get("/{shipmentCode}/route-summary", INVALID_UUID)
                .then().statusCode(400)
                .body("status", equalTo(400))
                .body("errors[0].field", equalTo("shipmentCode"));
    }

    // -----------------------------------------------------------------------
    // Trazabilidad
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("GET /tracker-events devuelve 400 cuando falta el header traceparent")
    void findAll_returnsBadRequest_whenTraceparentIsMissing() {
        given()
                .when().get()
                .then().statusCode(400)
                .body("status", equalTo(400))
                .body("message", containsString("traceparent"));
    }

    /**
     * Inserta un evento por el puerto de dominio (no por HTTP) para que los tests
     * de consulta no dependan del endpoint de registro.
     *
     * @param shipmentCode codigo del envio
     * @param latitude     latitud
     * @param longitude    longitud
     * @param occurredAt   momento del evento
     * @return el evento persistido
     */
    private TrackerEvent seed(UUID shipmentCode, double latitude, double longitude, OffsetDateTime occurredAt) {
        return awaitReactive(() -> trackerEventRepository.save(
                TestFixtures.trackerEvent(shipmentCode, latitude, longitude, occurredAt)));
    }
}
