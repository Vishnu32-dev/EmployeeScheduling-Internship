package org.acme.employeescheduling.solver;

/**
 * Utility class for geographic calculations using the Haversine formula.
 * Used to compute distances between ASM home locations and dealer locations
 * for travel limit constraints.
 */
public final class GeoUtils {

    private static final double EARTH_RADIUS_KM = 6371.0;

    private GeoUtils() {
        // Utility class — no instantiation
    }

    /**
     * Calculates the great-circle distance between two points on Earth
     * using the Haversine formula.
     *
     * @param lat1 Latitude of point 1 in degrees
     * @param lon1 Longitude of point 1 in degrees
     * @param lat2 Latitude of point 2 in degrees
     * @param lon2 Longitude of point 2 in degrees
     * @return Distance in kilometers
     */
    public static double distanceKm(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);

        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                 + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                 * Math.sin(dLon / 2) * Math.sin(dLon / 2);

        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));

        return EARTH_RADIUS_KM * c;
    }

    /**
     * Computes the centroid (average) of a set of lat/lon coordinates.
     * Used to determine ASM home location from their assigned dealers.
     *
     * @param latitudes  Array of latitude values
     * @param longitudes Array of longitude values
     * @return double[2] where [0] = centroid latitude, [1] = centroid longitude
     */
    public static double[] centroid(double[] latitudes, double[] longitudes) {
        if (latitudes == null || latitudes.length == 0) {
            return new double[]{0.0, 0.0};
        }

        double sumLat = 0;
        double sumLon = 0;
        for (int i = 0; i < latitudes.length; i++) {
            sumLat += latitudes[i];
            sumLon += longitudes[i];
        }

        return new double[]{sumLat / latitudes.length, sumLon / longitudes.length};
    }
}
