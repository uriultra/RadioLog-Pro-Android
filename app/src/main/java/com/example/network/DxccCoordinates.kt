package com.example.network

import com.example.util.LatLon

/**
 * Approximate central coordinates for ARRL DXCC entity codes and CQ zones (fallback)
 * used for offline beam heading / distance estimation and plotting on the Worked World Map
 * when a station's exact Maidenhead grid square is not yet known.
 */
object DxccCoordinates {
    private val BY_DXCC: Map<String, LatLon> = mapOf(
        "1" to LatLon(56.1, -106.3),   // Canada
        "3" to LatLon(33.9, 67.7),     // Afghanistan
        "5" to LatLon(60.2, 20.0),     // Aland Is.
        "6" to LatLon(64.2, -152.5),   // Alaska
        "7" to LatLon(41.2, 20.2),     // Albania
        "9" to LatLon(-14.3, -170.7),  // American Samoa
        "11" to LatLon(11.7, 92.7),    // Andaman & Nicobar
        "12" to LatLon(18.2, -63.1),   // Anguilla
        "13" to LatLon(-75.0, 0.0),    // Antarctica
        "14" to LatLon(40.1, 45.0),    // Armenia
        "15" to LatLon(61.5, 105.3),   // Asiatic Russia
        "18" to LatLon(40.1, 47.6),    // Azerbaijan
        "21" to LatLon(39.6, 2.9),     // Balearic Is.
        "22" to LatLon(7.5, 134.6),    // Palau
        "24" to LatLon(-54.4, 3.4),    // Bouvet
        "27" to LatLon(53.7, 28.0),    // Belarus
        "29" to LatLon(28.3, -16.6),   // Canary Is.
        "32" to LatLon(35.9, -5.3),    // Ceuta & Melilla
        "33" to LatLon(-7.3, 72.4),    // Chagos Is.
        "35" to LatLon(-10.5, 105.7),  // Christmas I.
        "40" to LatLon(35.2, 24.9),    // Crete
        "45" to LatLon(36.4, 28.2),    // Dodecanese
        "46" to LatLon(5.5, 115.6),    // East Malaysia
        "47" to LatLon(-27.1, -109.4), // Easter I.
        "49" to LatLon(1.6, 10.3),     // Equatorial Guinea
        "50" to LatLon(23.6, -102.5),  // Mexico
        "51" to LatLon(15.2, 39.8),    // Eritrea
        "52" to LatLon(58.6, 25.0),    // Estonia
        "53" to LatLon(9.1, 40.5),     // Ethiopia
        "54" to LatLon(55.8, 37.6),    // European Russia
        "56" to LatLon(-3.9, -32.4),   // Fernando de Noronha
        "60" to LatLon(25.0, -77.4),   // Bahamas
        "61" to LatLon(80.5, 58.0),    // Franz Josef Land
        "62" to LatLon(13.2, -59.5),   // Barbados
        "63" to LatLon(4.0, -53.0),    // French Guiana
        "64" to LatLon(32.3, -64.8),   // Bermuda
        "65" to LatLon(18.4, -64.6),   // British Virgin Is.
        "66" to LatLon(17.2, -88.5),   // Belize
        "69" to LatLon(19.3, -81.3),   // Cayman Is.
        "70" to LatLon(21.5, -77.8),   // Cuba
        "71" to LatLon(-0.7, -90.4),   // Galapagos Is.
        "72" to LatLon(18.7, -70.2),   // Dominican Republic
        "74" to LatLon(13.8, -88.9),   // El Salvador
        "75" to LatLon(42.3, 43.4),    // Georgia
        "76" to LatLon(15.8, -90.2),   // Guatemala
        "77" to LatLon(12.1, -61.7),   // Grenada
        "78" to LatLon(18.9, -72.3),   // Haiti
        "79" to LatLon(16.2, -61.5),   // Guadeloupe
        "80" to LatLon(15.2, -86.2),   // Honduras
        "82" to LatLon(18.1, -77.3),   // Jamaica
        "84" to LatLon(14.6, -61.0),   // Martinique
        "86" to LatLon(12.9, -85.2),   // Nicaragua
        "88" to LatLon(8.5, -80.8),    // Panama
        "89" to LatLon(21.8, -71.8),   // Turks & Caicos
        "90" to LatLon(10.7, -61.2),   // Trinidad & Tobago
        "91" to LatLon(12.5, -70.0),   // Aruba
        "94" to LatLon(17.1, -61.8),   // Antigua & Barbuda
        "95" to LatLon(15.4, -61.4),   // Dominica
        "96" to LatLon(16.7, -62.2),   // Montserrat
        "97" to LatLon(13.9, -61.0),   // St. Lucia
        "98" to LatLon(13.2, -61.2),   // St. Vincent
        "100" to LatLon(-38.4, -63.6), // Argentina
        "103" to LatLon(13.4, 144.8),  // Guam
        "104" to LatLon(-16.3, -63.6), // Bolivia
        "105" to LatLon(19.9, -75.1),  // Guantanamo Bay
        "106" to LatLon(49.5, -2.6),   // Guernsey
        "107" to LatLon(9.9, -9.7),    // Guinea
        "108" to LatLon(-14.2, -51.9), // Brazil
        "109" to LatLon(11.8, -15.2),  // Guinea-Bissau
        "110" to LatLon(20.8, -156.3), // Hawaii
        "112" to LatLon(-35.7, -71.5), // Chile
        "114" to LatLon(54.2, -4.5),   // Isle of Man
        "116" to LatLon(4.6, -74.3),   // Colombia
        "117" to LatLon(46.2, 6.1),    // ITU HQ
        "118" to LatLon(71.0, -8.3),   // Jan Mayen
        "120" to LatLon(-1.8, -78.2),  // Ecuador
        "122" to LatLon(49.2, -2.1),   // Jersey
        "126" to LatLon(54.7, 20.5),   // Kaliningrad
        "129" to LatLon(4.9, -58.9),   // Guyana
        "130" to LatLon(48.0, 66.9),   // Kazakhstan
        "132" to LatLon(-23.4, -58.4), // Paraguay
        "135" to LatLon(41.2, 74.8),   // Kyrgyzstan
        "136" to LatLon(-9.2, -75.0),  // Peru
        "137" to LatLon(36.5, 127.9),  // South Korea
        "140" to LatLon(3.9, -56.0),   // Suriname
        "141" to LatLon(-51.8, -59.5), // Falkland Is.
        "143" to LatLon(19.9, 102.5),  // Laos
        "144" to LatLon(-32.5, -55.8), // Uruguay
        "145" to LatLon(56.9, 24.6),   // Latvia
        "146" to LatLon(55.2, 23.9),   // Lithuania
        "148" to LatLon(6.4, -66.6),   // Venezuela
        "149" to LatLon(37.7, -25.7),  // Azores
        "150" to LatLon(-25.3, 133.8), // Australia
        "152" to LatLon(22.2, 113.5),  // Macao
        "159" to LatLon(3.2, 73.2),    // Maldives
        "160" to LatLon(-13.8, 172.1), // Samoa
        "163" to LatLon(-6.3, 143.9),  // Papua New Guinea
        "165" to LatLon(-20.3, 57.6),  // Mauritius
        "167" to LatLon(50.8, 4.5),    // Belgium (historic/alias)
        "169" to LatLon(-12.8, 45.2),  // Mayotte
        "170" to LatLon(-40.9, 174.9), // New Zealand
        "175" to LatLon(-17.7, -149.4),// French Polynesia
        "176" to LatLon(-17.7, 178.1), // Fiji
        "179" to LatLon(47.4, 28.4),   // Moldova
        "181" to LatLon(-18.7, 35.5),  // Mozambique
        "182" to LatLon(18.4, -75.0),  // Navassa
        "185" to LatLon(-9.6, 160.2),  // Solomon Is.
        "187" to LatLon(13.5, 8.1),    // Niger
        "190" to LatLon(-14.3, -170.7),// Samoa
        "195" to LatLon(40.5, 16.5),   // Annobon / fallback
        "202" to LatLon(18.2, -66.6),  // Puerto Rico
        "203" to LatLon(42.5, 1.5),    // Andorra
        "206" to LatLon(47.5, 14.6),   // Austria
        "207" to LatLon(-19.7, 63.4),  // Rodrigues
        "209" to LatLon(50.5, 4.5),    // Belgium
        "211" to LatLon(62.2, -6.8),   // Faroe Is.
        "212" to LatLon(42.7, 25.5),   // Bulgaria
        "214" to LatLon(42.0, 9.0),    // Corsica
        "215" to LatLon(35.1, 33.4),   // Cyprus
        "221" to LatLon(56.3, 9.5),    // Denmark
        "222" to LatLon(62.0, -6.8),   // Faroe Is.
        "223" to LatLon(52.4, -1.5),   // England
        "224" to LatLon(61.9, 25.7),   // Finland
        "225" to LatLon(40.1, 9.0),    // Sardinia
        "227" to LatLon(46.2, 2.2),    // France
        "230" to LatLon(51.2, 10.5),   // Fed. Rep. of Germany
        "233" to LatLon(36.1, -5.4),   // Gibraltar
        "236" to LatLon(39.1, 21.8),   // Greece
        "237" to LatLon(71.7, -42.6),  // Greenland
        "239" to LatLon(47.2, 19.5),   // Hungary
        "242" to LatLon(65.0, -19.0),  // Iceland
        "245" to LatLon(53.4, -8.2),   // Ireland
        "246" to LatLon(41.9, 12.5),   // Sovereign Mil. Order of Malta
        "248" to LatLon(41.9, 12.6),   // Italy
        "251" to LatLon(47.2, 9.6),    // Liechtenstein
        "254" to LatLon(49.8, 6.1),    // Luxembourg
        "256" to LatLon(32.7, -16.9),  // Madeira Is.
        "257" to LatLon(35.9, 14.4),   // Malta
        "259" to LatLon(77.9, 20.9),   // Svalbard
        "260" to LatLon(43.7, 7.4),    // Monaco
        "263" to LatLon(52.1, 5.3),    // Netherlands
        "265" to LatLon(54.8, -6.5),   // Northern Ireland
        "266" to LatLon(60.5, 8.5),    // Norway
        "269" to LatLon(51.9, 19.1),   // Poland
        "272" to LatLon(39.4, -8.2),   // Portugal
        "275" to LatLon(45.9, 25.0),   // Romania
        "278" to LatLon(43.9, 12.5),   // San Marino
        "279" to LatLon(56.5, -4.2),   // Scotland
        "280" to LatLon(44.8, 20.5),   // Serbia
        "281" to LatLon(40.5, -3.7),   // Spain
        "284" to LatLon(60.1, 18.6),   // Sweden
        "285" to LatLon(18.3, -64.9),  // US Virgin Is.
        "287" to LatLon(46.8, 8.2),    // Switzerland
        "288" to LatLon(48.4, 31.2),   // Ukraine
        "289" to LatLon(40.8, -74.0),  // United Nations HQ
        "291" to LatLon(39.8, -98.6),  // United States
        "292" to LatLon(41.4, 64.6),   // Uzbekistan
        "294" to LatLon(52.1, -3.8),   // Wales
        "295" to LatLon(41.9, 12.5),   // Vatican
        "296" to LatLon(44.0, 20.9),   // Serbia
        "299" to LatLon(4.2, 101.9),   // West Malaysia
        "301" to LatLon(12.9, -61.3),  // St. Lucia alias
        "304" to LatLon(26.1, 50.6),   // Bahrain
        "305" to LatLon(23.7, 90.4),   // Bangladesh
        "306" to LatLon(27.5, 90.4),   // Bhutan
        "308" to LatLon(9.7, -83.8),   // Costa Rica
        "309" to LatLon(21.9, 96.0),   // Myanmar
        "312" to LatLon(12.6, 104.9),  // Cambodia
        "315" to LatLon(7.9, 80.8),    // Sri Lanka
        "318" to LatLon(35.9, 104.2),  // China
        "321" to LatLon(22.3, 114.2),  // Hong Kong
        "324" to LatLon(20.6, 79.0),   // India
        "327" to LatLon(-0.8, 113.9),  // Indonesia
        "330" to LatLon(32.4, 53.7),   // Iran
        "333" to LatLon(33.2, 43.7),   // Iraq
        "336" to LatLon(31.5, 34.8),   // Israel
        "339" to LatLon(36.2, 138.3),  // Japan
        "342" to LatLon(31.2, 36.5),   // Jordan
        "345" to LatLon(4.5, 114.7),   // Brunei
        "348" to LatLon(29.3, 47.5),   // Kuwait
        "354" to LatLon(33.9, 35.9),   // Lebanon
        "363" to LatLon(46.9, 103.8),  // Mongolia
        "369" to LatLon(28.4, 84.1),   // Nepal
        "370" to LatLon(21.5, 55.9),   // Oman
        "372" to LatLon(30.4, 69.3),   // Pakistan
        "375" to LatLon(12.9, 121.8),  // Philippines
        "376" to LatLon(25.4, 51.2),   // Qatar
        "378" to LatLon(23.9, 45.1),   // Saudi Arabia
        "379" to LatLon(-4.7, 55.5),   // Seychelles
        "381" to LatLon(1.4, 103.8),   // Singapore
        "382" to LatLon(11.8, 42.6),   // Djibouti
        "384" to LatLon(34.8, 39.0),   // Syria
        "386" to LatLon(23.7, 121.0),  // Taiwan
        "387" to LatLon(15.9, 101.0),  // Thailand
        "390" to LatLon(39.0, 35.2),   // Turkey
        "391" to LatLon(23.4, 53.8),   // UAE
        "400" to LatLon(28.0, 1.7),    // Algeria
        "401" to LatLon(-11.2, 17.9),  // Angola
        "402" to LatLon(-22.3, 24.7),  // Botswana
        "404" to LatLon(-3.4, 29.9),   // Burundi
        "406" to LatLon(7.4, 12.4),    // Cameroon
        "409" to LatLon(16.0, -24.0),  // Cape Verde
        "410" to LatLon(6.6, 20.9),    // Central African Rep.
        "411" to LatLon(15.5, 18.7),   // Chad
        "412" to LatLon(-11.9, 43.3),  // Comoros
        "414" to LatLon(-4.0, 21.8),   // Dem. Rep. of the Congo
        "416" to LatLon(9.3, 2.3),     // Benin
        "420" to LatLon(-0.8, 11.6),   // Gabon
        "422" to LatLon(13.4, -15.3),  // Gambia
        "424" to LatLon(7.9, -1.0),    // Ghana
        "428" to LatLon(7.5, -5.5),    // Cote d'Ivoire
        "430" to LatLon(-0.0, 37.9),   // Kenya
        "432" to LatLon(-29.6, 28.2),  // Lesotho
        "434" to LatLon(6.4, -9.4),    // Liberia
        "436" to LatLon(26.3, 17.2),   // Libya
        "438" to LatLon(-18.8, 46.9),  // Madagascar
        "440" to LatLon(-13.3, 34.3),  // Malawi
        "442" to LatLon(17.6, -4.0),   // Mali
        "444" to LatLon(21.0, -10.9),  // Mauritania
        "446" to LatLon(31.8, -7.1),   // Morocco
        "450" to LatLon(9.1, 8.7),     // Nigeria
        "452" to LatLon(-1.9, 29.9),   // Rwanda
        "453" to LatLon(-21.1, 55.5),  // Reunion I.
        "454" to LatLon(14.5, -14.5),  // Senegal
        "456" to LatLon(8.5, -11.8),   // Sierra Leone
        "458" to LatLon(5.2, 46.2),    // Somalia
        "462" to LatLon(-30.6, 22.9),  // South Africa
        "464" to LatLon(-22.9, 18.5),  // Namibia
        "466" to LatLon(12.9, 30.2),   // Sudan
        "468" to LatLon(-26.5, 31.5),  // Eswatini
        "470" to LatLon(-6.4, 34.9),   // Tanzania
        "474" to LatLon(33.9, 9.5),    // Tunisia
        "478" to LatLon(30.1, 31.2),   // Egypt
        "480" to LatLon(12.2, -1.6),   // Burkina Faso
        "482" to LatLon(-13.1, 27.8),  // Zambia
        "483" to LatLon(8.6, 0.8),     // Togo
        "490" to LatLon(-19.0, 29.2),  // Zimbabwe
        "492" to LatLon(48.7, 19.7),   // Slovakia (alt)
        "497" to LatLon(45.1, 15.2),   // Croatia
        "499" to LatLon(46.2, 14.9),   // Slovenia
        "501" to LatLon(43.9, 17.7),   // Bosnia-Herzegovina
        "502" to LatLon(41.6, 21.7),   // North Macedonia
        "503" to LatLon(49.8, 15.5),   // Czech Republic
        "504" to LatLon(48.7, 19.7),   // Slovak Republic
        "514" to LatLon(42.7, 19.4),   // Montenegro
        "517" to LatLon(12.2, -68.9),  // Curacao
        "520" to LatLon(12.2, -68.3),  // Bonaire
        "522" to LatLon(42.6, 20.9)    // Republic of Kosovo
    )

    private val BY_CQ_ZONE: Map<Int, LatLon> = mapOf(
        1 to LatLon(64.0, -150.0), 2 to LatLon(58.0, -75.0), 3 to LatLon(38.0, -118.0),
        4 to LatLon(42.0, -95.0), 5 to LatLon(39.0, -76.0), 6 to LatLon(22.0, -102.0),
        7 to LatLon(12.0, -85.0), 8 to LatLon(18.0, -68.0), 9 to LatLon(6.0, -70.0),
        10 to LatLon(-5.0, -76.0), 11 to LatLon(-15.0, -52.0), 12 to LatLon(-35.0, -71.0),
        13 to LatLon(-36.0, -62.0), 14 to LatLon(49.0, 2.0), 15 to LatLon(46.0, 15.0),
        16 to LatLon(54.0, 34.0), 17 to LatLon(52.0, 62.0), 18 to LatLon(60.0, 96.0),
        19 to LatLon(62.0, 140.0), 20 to LatLon(38.0, 28.0), 21 to LatLon(30.0, 48.0),
        22 to LatLon(21.0, 79.0), 23 to LatLon(44.0, 98.0), 24 to LatLon(32.0, 114.0),
        25 to LatLon(36.0, 138.0), 26 to LatLon(16.0, 102.0), 27 to LatLon(12.0, 128.0),
        28 to LatLon(-2.0, 118.0), 29 to LatLon(-26.0, 122.0), 30 to LatLon(-28.0, 146.0),
        31 to LatLon(18.0, -158.0), 32 to LatLon(-28.0, 174.0), 33 to LatLon(32.0, -6.0),
        34 to LatLon(22.0, 26.0), 35 to LatLon(10.0, -6.0), 36 to LatLon(-4.0, 18.0),
        37 to LatLon(-2.0, 37.0), 38 to LatLon(-26.0, 24.0), 39 to LatLon(-20.0, 50.0),
        40 to LatLon(66.0, -24.0)
    )

    fun getApproximateLatLon(dxccCode: String?, cqZone: String? = null): LatLon? {
        val code = dxccCode?.trim()?.trimStart('0')
        if (!code.isNullOrEmpty()) {
            BY_DXCC[code]?.let { return it }
        }
        val zone = cqZone?.trim()?.toIntOrNull()
        if (zone != null) {
            BY_CQ_ZONE[zone]?.let { return it }
        }
        return null
    }
}
