package com.mitocode.system.trackerservice.domain.service;



import com.mitocode.system.trackerservice.domain.model.GeoLocation;
import io.smallrye.mutiny.Uni;
import java.util.Optional;

/**
 * Puerto de dominio (salida) para geocodificación. Las capas de dominio y
 * aplicación dependen solo de esta abstracción; la implementación concreta vive
 * en {@code infrastructure/output/client/nominatim}.
 */
public interface GeocodingService {

    /**
     * Geocodificación directa: dirección o texto de lugar → coordenadas.
     *
     * @param address dirección o lugar a buscar; si es vacío devuelve {@code Optional.empty()}
     * @return la mejor coincidencia o vacío si no hay resultados
     */
    Uni<Optional<GeoLocation>> search(String address);

    /**
     * Geocodificación inversa: coordenadas → dirección o descripción del lugar.
     *
     * @param latitude  latitud en grados decimales (WGS84)
     * @param longitude longitud en grados decimales (WGS84)
     * @return la ubicación encontrada o vacío si no hay resultados
     */
    Uni<Optional<GeoLocation>> reverse(double latitude, double longitude);
}
