package com.mitocode.system.trackerservice.infrastructure.output.client.nominatim;

import io.smallrye.mutiny.Uni;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.QueryParam;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

import java.util.List;

/**
 * Cliente REST (MicroProfile) para la API pública de Nominatim. La URL base y
 * las cabeceras se configuran bajo la clave {@code nominatim}
 * (quarkus.rest-client.nominatim.*).
 */
@RegisterRestClient(configKey = "nominatim")
@Path("/")
public interface NominatimClient {

    /**
     * {@code jsonv2} es obligatorio: el servidor público redirige a la Web UI
     * cuando se omite {@code format}.
     */
    String FORMAT_JSONV2 = "jsonv2";

    /**
     * Geocodificación directa.
     *
     * @param query          dirección o lugar a buscar
     * @param format         formato de salida (usar {@link #FORMAT_JSONV2})
     * @param limit          número máximo de resultados
     * @param addressDetails 1 para incluir el desglose de la dirección, 0 si no
     * @return lista de coincidencias
     */
    @GET
    @Path("/search")
    Uni<List<NominatimPlaceDto>> search(
            @QueryParam("q") String query,
            @QueryParam("format") String format,
            @QueryParam("limit") int limit,
            @QueryParam("addressdetails") int addressDetails);

    /**
     * Geocodificación inversa.
     *
     * @param latitude        latitud en grados decimales
     * @param longitude       longitud en grados decimales
     * @param format          formato de salida (usar {@link #FORMAT_JSONV2})
     * @param addressDetails  1 para incluir el desglose de la dirección, 0 si no
     * @return la ubicación correspondiente
     */
    @GET
    @Path("/reverse")
    Uni<NominatimPlaceDto> reverse(
            @QueryParam("lat") double latitude,
            @QueryParam("lon") double longitude,
            @QueryParam("format") String format,
            @QueryParam("addressdetails") int addressDetails);


    /**
     * Estado del proveedor. Se usa desde el health check para verificar que el
     * servicio de geocodificación responde.
     *
     * @return el estado reportado por Nominatim
     */
    @GET
    @Path("/status")
    Uni<NominatimStatusDto> status();
}
