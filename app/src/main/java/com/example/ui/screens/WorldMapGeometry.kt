package com.example.ui.screens

/**
 * Simplified offline world continent outlines in (latitude, longitude) pairs
 * for rendering the Worked World Map with zero external map SDK or API key dependencies.
 */
internal object WorldMapGeometry {
    val CONTINENTS: List<List<Pair<Double, Double>>> = listOf(
        // North America
        listOf(
            70.0 to -162.0, 71.0 to -156.0, 69.0 to -141.0, 70.0 to -126.0, 68.0 to -110.0,
            66.0 to -95.0, 63.0 to -85.0, 58.0 to -78.0, 61.0 to -75.0, 62.0 to -66.0,
            55.0 to -56.0, 47.0 to -53.0, 44.0 to -63.0, 41.0 to -70.0, 35.0 to -75.0,
            25.0 to -80.0, 30.0 to -85.0, 29.0 to -94.0, 22.0 to -97.0, 21.0 to -87.0,
            16.0 to -84.0, 9.0 to -78.0, 8.0 to -82.0, 14.0 to -92.0, 18.0 to -104.0,
            23.0 to -106.0, 31.0 to -114.0, 32.0 to -117.0, 38.0 to -123.0, 48.0 to -125.0,
            55.0 to -132.0, 60.0 to -141.0, 59.0 to -152.0, 55.0 to -163.0, 60.0 to -166.0,
            65.0 to -168.0
        ),
        // Greenland
        listOf(
            82.0 to -28.0, 79.0 to -18.0, 70.0 to -22.0, 60.0 to -43.0,
            65.0 to -53.0, 73.0 to -57.0, 78.0 to -68.0, 82.0 to -52.0
        ),
        // Cuba / Caribbean hint
        listOf(23.0 to -84.5, 22.0 to -78.0, 20.0 to -74.5, 20.5 to -77.5, 22.0 to -84.0),
        // South America
        listOf(
            11.0 to -74.0, 10.0 to -62.0, 5.0 to -52.0, 0.0 to -49.0, -5.0 to -35.0,
            -13.0 to -39.0, -23.0 to -43.0, -34.0 to -53.0, -42.0 to -64.0, -54.0 to -68.0,
            -55.0 to -72.0, -45.0 to -75.0, -33.0 to -72.0, -18.0 to -71.0, -5.0 to -81.0,
            5.0 to -77.0
        ),
        // Europe
        listOf(
            70.0 to 29.0, 66.0 to 40.0, 60.0 to 30.0, 55.0 to 21.0, 54.0 to 10.0,
            51.0 to 2.0, 48.0 to -4.0, 43.0 to -2.0, 43.0 to -9.0, 36.0 to -9.0,
            36.0 to -5.0, 40.0 to 0.0, 43.0 to 5.0, 44.0 to 9.0, 40.0 to 16.0,
            38.0 to 16.0, 45.0 to 13.0, 41.0 to 19.0, 37.0 to 22.0, 40.0 to 26.0,
            46.0 to 30.0, 46.0 to 38.0, 55.0 to 45.0, 64.0 to 45.0, 68.0 to 38.0
        ),
        // Scandinavia extension
        listOf(
            57.0 to 12.0, 60.0 to 5.0, 64.0 to 10.0, 70.0 to 19.0,
            71.0 to 28.0, 66.0 to 24.0, 60.0 to 20.0, 56.0 to 15.0
        ),
        // UK & Ireland
        listOf(58.5 to -5.0, 58.0 to -2.0, 55.0 to -1.0, 52.5 to 1.7, 50.2 to -5.2, 53.5 to -4.5, 56.0 to -5.5),
        listOf(55.2 to -7.0, 54.5 to -5.5, 52.0 to -6.5, 51.8 to -9.5, 54.2 to -9.8),
        // Iceland
        listOf(66.2 to -23.0, 66.0 to -14.5, 63.5 to -16.0, 64.0 to -22.5),
        // Africa
        listOf(
            35.5 to -6.0, 37.0 to 10.0, 32.0 to 15.0, 32.0 to 25.0, 31.0 to 32.5,
            22.0 to 37.0, 12.0 to 44.0, 11.5 to 51.0, 2.0 to 45.5, -10.0 to 40.5,
            -25.0 to 35.0, -34.0 to 25.5, -34.5 to 18.5, -22.0 to 14.0, -6.0 to 12.0,
            4.0 to 9.5, 5.0 to -4.0, 6.0 to -11.0, 15.0 to -17.5, 22.0 to -17.0,
            30.0 to -10.0
        ),
        // Madagascar
        listOf(-12.5 to 49.0, -16.0 to 50.0, -25.0 to 47.0, -25.0 to 44.0, -16.0 to 45.0),
        // Asia (mainland + Middle East + India + SE Asia + China + Siberia)
        listOf(
            68.0 to 38.0, 72.0 to 60.0, 73.0 to 90.0, 76.0 to 110.0, 72.0 to 140.0,
            66.0 to 176.0, 61.0 to 165.0, 52.0 to 157.0, 55.0 to 141.0, 44.0 to 135.0,
            35.0 to 129.0, 38.0 to 126.0, 40.0 to 120.0, 31.0 to 122.0, 22.0 to 114.0,
            20.0 to 106.0, 11.0 to 109.0, 10.0 to 104.0, 13.0 to 100.0, 2.0 to 103.5,
            10.0 to 98.5, 17.0 to 97.0, 22.0 to 91.0, 16.0 to 81.0, 8.0 to 77.5,
            21.0 to 72.5, 25.0 to 66.0, 26.0 to 56.0, 22.5 to 59.5, 12.5 to 44.0,
            21.0 to 39.0, 29.5 to 35.0, 33.5 to 35.5, 36.5 to 36.0, 37.0 to 27.0,
            41.0 to 29.0, 42.0 to 41.0, 46.0 to 38.0, 55.0 to 45.0, 64.0 to 45.0
        ),
        // Japan
        listOf(44.5 to 145.0, 41.0 to 141.0, 35.5 to 140.5, 33.5 to 135.0, 31.0 to 131.0, 35.0 to 132.5, 38.5 to 139.0, 43.0 to 141.0),
        // Indonesia / Borneo / Sumatra hint
        listOf(5.0 to 95.5, -5.5 to 105.5, -6.0 to 104.5, 3.0 to 97.0),
        listOf(-6.2 to 106.0, -8.5 to 116.0, -8.0 to 114.5, -6.0 to 107.0),
        listOf(6.0 to 116.0, 1.0 to 119.0, -3.5 to 116.0, -2.5 to 110.0, 2.0 to 109.5),
        // Philippines
        listOf(18.5 to 121.0, 15.0 to 123.5, 7.0 to 126.0, 7.5 to 123.0, 14.0 to 120.0),
        // Australia
        listOf(
            -12.0 to 131.0, -11.0 to 142.0, -17.0 to 146.0, -25.0 to 153.0, -37.5 to 150.0,
            -38.0 to 141.0, -32.0 to 133.0, -35.0 to 117.5, -26.0 to 113.5, -20.0 to 118.0,
            -14.5 to 126.0
        ),
        // New Zealand
        listOf(-35.0 to 173.5, -38.0 to 178.0, -41.5 to 174.5, -39.0 to 174.0),
        listOf(-41.0 to 173.0, -44.0 to 171.0, -46.5 to 167.5, -43.5 to 169.0),
        // Antarctica strip
        listOf(
            -70.0 to -180.0, -68.0 to -120.0, -72.0 to -60.0, -66.0 to -58.0,
            -72.0 to -15.0, -70.0 to 30.0, -68.0 to 70.0, -67.0 to 120.0,
            -72.0 to 170.0, -75.0 to 180.0, -89.5 to 180.0, -89.5 to -180.0
        )
    )
}
