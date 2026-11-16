-- ======================================================================
-- V1: Creacion del esquema inicial de eventos de tracking
-- ======================================================================

-- Cada fila representa un evento de tracking de un envio en un momento dado,
-- con sus coordenadas y la direccion resuelta por geocodificacion inversa.
CREATE TABLE tracker_events (
    id                UUID            NOT NULL,
    shipment_code     UUID            NOT NULL,
    latitude          DOUBLE PRECISION NOT NULL,
    longitude         DOUBLE PRECISION NOT NULL,
    formatted_address VARCHAR(512)    NOT NULL,
    street            VARCHAR(255),
    city              VARCHAR(255),
    postal_code       VARCHAR(64),
    country           VARCHAR(255),
    occurred_at       TIMESTAMPTZ     NOT NULL,
    CONSTRAINT pk_tracker_events PRIMARY KEY (id)
);

-- Indice para recuperar el historial de tracking de un envio.
CREATE INDEX idx_tracker_events_shipment_code ON tracker_events (shipment_code);
