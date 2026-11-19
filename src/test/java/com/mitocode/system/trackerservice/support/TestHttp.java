package com.mitocode.system.trackerservice.support;

import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;

import static io.restassured.RestAssured.given;

/**
 * Punto unico para armar las peticiones HTTP de los tests.
 * <p>
 * {@code RequestResponseLoggingFilter} exige el header W3C {@code traceparent}
 * en todas las peticiones: sin el, la API responde {@code 400}. Centralizarlo
 * aqui evita repetir el header en cada test y deja claro por que esta.
 */
public final class TestHttp {

    /**
     * Header valido del estandar W3C Trace Context:
     * {@code version-traceId-parentId-flags}.
     */
    public static final String TRACEPARENT =
            "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01";

    private TestHttp() {
    }

    /**
     * Especificacion base para peticiones JSON con trazabilidad valida.
     * RestAssured ya tiene el {@code baseURI}, el puerto y el {@code basePath}
     * que Quarkus configura (incluido el root path y el {@code @TestHTTPEndpoint}).
     *
     * @return la especificacion de la peticion
     */
    public static RequestSpecification json() {
        return given()
                .header("traceparent", TRACEPARENT)
                .contentType(ContentType.JSON);
    }
}
