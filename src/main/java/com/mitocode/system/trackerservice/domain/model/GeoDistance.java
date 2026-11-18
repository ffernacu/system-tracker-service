package com.mitocode.system.trackerservice.domain.model;

/**
 * Utilidad de dominio para medir distancias sobre la esfera terrestre con la
 * fórmula de Haversine. Sin dependencias de framework: solo matemática, para que
 * no arrastre infraestructura hacia el dominio.
 */
public final class GeoDistance {

    // Radio medio terrestre en kilómetros (valor del IUGG).
    private static final double EARTH_RADIUS_KM = 6371.0088;

    private GeoDistance() {
    }

    /**
     * Distancia en kilómetros entre dos puntos (WGS84).
     *
     * @param latitude1  latitud del primer punto
     * @param longitude1 longitud del primer punto
     * @param latitude2  latitud del segundo punto
     * @param longitude2 longitud del segundo punto
     * @return la distancia en kilómetros
     */
    public static double haversineKm(double latitude1, double longitude1,
                                     double latitude2, double longitude2) {
        double deltaLat = Math.toRadians(latitude2 - latitude1);
        double deltaLon = Math.toRadians(longitude2 - longitude1);
        double lat1 = Math.toRadians(latitude1);
        double lat2 = Math.toRadians(latitude2);

        double a = Math.sin(deltaLat / 2) * Math.sin(deltaLat / 2)
                + Math.cos(lat1) * Math.cos(lat2)
                * Math.sin(deltaLon / 2) * Math.sin(deltaLon / 2);
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(a));
    }
}
