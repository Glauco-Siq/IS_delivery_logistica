package br.com.delivery.despacho.services.utils;

public class Haversine {
    private static final double RAIO_TERRA_METROS = 6_371_000.0;

    public static Integer calcularDistanciaMetros(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);

        double radLat1 = Math.toRadians(lat1);
        double radLat2 = Math.toRadians(lat2);

        double sinHalfLat = Math.sin(dLat / 2);
        double sinHalfLon = Math.sin(dLon / 2);

        double a = sinHalfLat * sinHalfLat
            + Math.cos(radLat1) * Math.cos(radLat2) * sinHalfLon * sinHalfLon;

        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));

        return (int) Math.round(RAIO_TERRA_METROS * c);
    }
}
