package com.mitocode.system.trackerservice.support;

import com.mitocode.system.trackerservice.domain.model.GeoLocation;
import com.mitocode.system.trackerservice.domain.model.TrackerEvent;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Datos de prueba compartidos por los tests. Centralizarlos evita que cada test
 * invente sus propios valores y que las aserciones dependan de literales
 * repetidos.
 * <p>
 * Las fechas se truncan a microsegundos porque PostgreSQL ({@code TIMESTAMPTZ})
 * no conserva los nanosegundos: asi la comparacion despues de ida y vuelta por
 * la base de datos es estable.
 */
public final class TestFixtures {

    public static final UUID SHIPMENT_CODE = UUID.fromString("11111111-1111-1111-1111-111111111111");
    public static final UUID OTHER_SHIPMENT_CODE = UUID.fromString("22222222-2222-2222-2222-222222222222");

    public static final OffsetDateTime FIRST_OCCURRED_AT =
            OffsetDateTime.parse("2026-01-01T10:00:00Z").truncatedTo(ChronoUnit.MICROS);
    public static final OffsetDateTime SECOND_OCCURRED_AT =
            OffsetDateTime.parse("2026-01-01T11:00:00Z").truncatedTo(ChronoUnit.MICROS);
    public static final OffsetDateTime THIRD_OCCURRED_AT =
            OffsetDateTime.parse("2026-01-01T12:00:00Z").truncatedTo(ChronoUnit.MICROS);

    public static final String DISPLAY_NAME = "Av. Javier Prado Este 1234, Lima, Peru";
    public static final String STREET = "Av. Javier Prado Este 1234";
    public static final String CITY = "Lima";
    public static final String POSTAL_CODE = "15001";
    public static final String COUNTRY = "Peru";

    private TestFixtures() {
    }

    /**
     * Ubicacion por defecto usada por los mocks de geocodificacion.
     *
     * @return una ubicacion de dominio completa
     */
    public static GeoLocation geoLocation() {
        return geoLocation(-12.0464, -77.0428);
    }

    /**
     * Ubicacion con las coordenadas indicadas y el resto de campos por defecto.
     *
     * @param latitude  latitud
     * @param longitude longitud
     * @return la ubicacion de dominio
     */
    public static GeoLocation geoLocation(double latitude, double longitude) {
        return new GeoLocation(latitude, longitude, DISPLAY_NAME, STREET, CITY, POSTAL_CODE, COUNTRY);
    }

    /**
     * Evento de tracking con un id aleatorio.
     *
     * @param shipmentCode codigo del envio
     * @param latitude     latitud
     * @param longitude    longitud
     * @param occurredAt   momento del evento
     * @return el evento de dominio
     */
    public static TrackerEvent trackerEvent(UUID shipmentCode,
                                            double latitude,
                                            double longitude,
                                            OffsetDateTime occurredAt) {
        return trackerEvent(UUID.randomUUID(), shipmentCode, latitude, longitude, occurredAt);
    }

    /**
     * Evento de tracking con id explicito, util para comprobar ordenaciones.
     *
     * @param id           identificador del evento
     * @param shipmentCode codigo del envio
     * @param latitude     latitud
     * @param longitude    longitud
     * @param occurredAt   momento del evento
     * @return el evento de dominio
     */
    public static TrackerEvent trackerEvent(UUID id,
                                            UUID shipmentCode,
                                            double latitude,
                                            double longitude,
                                            OffsetDateTime occurredAt) {
        return new TrackerEvent(id, shipmentCode, latitude, longitude,
                DISPLAY_NAME, STREET, CITY, POSTAL_CODE, COUNTRY, occurredAt);
    }

    /**
     * Body JSON de {@code POST /tracker-events}. Se usa un mapa para que
     * RestAssured lo serialice y el test no dependa de un string escrito a mano.
     *
     * @param shipmentCode codigo del envio
     * @param latitude     latitud
     * @param longitude    longitud
     * @return el mapa listo para enviar como body
     */
    public static Map<String, Object> trackerEventBody(UUID shipmentCode, double latitude, double longitude) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("shipment_code", shipmentCode.toString());
        body.put("latitude", latitude);
        body.put("longitude", longitude);
        return body;
    }
}
