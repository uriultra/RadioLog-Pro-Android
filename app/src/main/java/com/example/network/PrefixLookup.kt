package com.example.network

/**
 * Official ARRL DXCC Entities, ITU Zones, and CQ Zones reference data.
 * Generated directly from official ARRL DXCC Current Entities list.
 */

fun getPrefixData(callsign: String): Map<String, String> {
    val call = callsign.uppercase().trim()
    if (call.isEmpty()) return emptyMap()

    val cleanCall = if (call.contains("/")) {
        val parts = call.split("/").map { it.trim() }.filter { it.isNotEmpty() }
        val commonModifiers = setOf("P", "M", "MM", "AM", "QRP", "A", "B", "R", "LGT", "PORTABLE", "MOBILE")
        val nonModifiers = parts.filter { it !in commonModifiers && !it.matches(Regex("^[0-9]$")) }
        fun isPurePrefixToken(token: String): Boolean {
            return token.isNotEmpty() && (token.last().isDigit() || token.none { it.isDigit() })
        }
        fun isFullCallsignToken(token: String): Boolean {
            return token.any { it.isDigit() } && token.last().isLetter() &&
                token.matches(Regex("^[A-Z0-9]{1,4}[0-9]+[A-Z0-9]+$"))
        }
        when {
            nonModifiers.isEmpty() -> parts.firstOrNull() ?: call
            nonModifiers.size == 1 -> nonModifiers[0]
            else -> {
                val first = nonModifiers.first()
                val last = nonModifiers.last()
                when {
                    isPurePrefixToken(first) -> first
                    isFullCallsignToken(first) && isPurePrefixToken(last) -> last
                    !isFullCallsignToken(first) && first.length <= 4 -> first
                    !isFullCallsignToken(last) && last.length <= 4 -> last
                    first.length <= 4 && nonModifiers.size >= 2 && isFullCallsignToken(nonModifiers[1]) -> first
                    else -> com.example.util.CallsignHelper.extractBaseCallsign(call)
                }
            }
        }
    } else call

    if (cleanCall.length >= 5) {
        val p5 = cleanCall.substring(0, 5)
        when (p5) {
            "RI1AN" -> return infoForCode("13")
        }
    }

    if (cleanCall.length >= 4) {
        val p4 = cleanCall.substring(0, 4)
        when (p4) {
            "VP2E" -> return infoForCode("12")
            "3Y0B", "3Y0I", "3Y0J" -> return infoForCode("24")
            "VK9X" -> return infoForCode("35")
            "TX5C" -> return infoForCode("36")
            "VK9C" -> return infoForCode("38")
            "CE0Y" -> return infoForCode("47")
            "PP0F", "PY0F" -> return infoForCode("56")
            "R1FJ", "RI1F" -> return infoForCode("61")
            "VP2V" -> return infoForCode("65")
            "VP2M" -> return infoForCode("96")
            "VK0H" -> return infoForCode("111")
            "4U0I", "4U1I" -> return infoForCode("117")
            "CE0Z" -> return infoForCode("125")
                        "KH7K" -> return infoForCode("138")
            "VK9L" -> return infoForCode("147")
            "VK0M" -> return infoForCode("153")
            "HK0M" -> return infoForCode("161")
            "VK9M" -> return infoForCode("171")
            "JD1M" -> return infoForCode("177")
            "SV2A" -> return infoForCode("180")
            "VK9N" -> return infoForCode("189")
            "JD1O" -> return infoForCode("192")
            "3Y0P" -> return infoForCode("199")
            "HK0A" -> return infoForCode("216")
            "CE0X" -> return infoForCode("217")
            "VP8G" -> return infoForCode("235")
            "VP8O" -> return infoForCode("238")
            "VP8S" -> return infoForCode("240")
            "VP8H" -> return infoForCode("241")
            "PP0S", "PY0S" -> return infoForCode("253")
            "PP0T", "PY0T" -> return infoForCode("273")
            "4U0U", "4U1U" -> return infoForCode("289")
            "VK9W" -> return infoForCode("303")
            "3D2R" -> return infoForCode("460")
            "3D2C" -> return infoForCode("489")
            "BV9P" -> return infoForCode("505")
            "FO0A", "TX5A" -> return infoForCode("508")
            "FO0M", "TX5M" -> return infoForCode("509")
            "TX3X" -> return infoForCode("512")
            "VP6D" -> return infoForCode("513")
            "KH8S" -> return infoForCode("515")
        }
    }

    if (cleanCall.matches(Regex("^[AKNW]L[0-9].*"))) return infoForCode("6")
    if (cleanCall.matches(Regex("^[AKNW]H[67][A-Z0-9].*"))) return infoForCode("110")
    if (cleanCall.matches(Regex("^(?:R[A-Z]?|U[A-I])[09].*"))) return infoForCode("15")

    if (cleanCall.length >= 3) {
        val p3 = cleanCall.substring(0, 3)
        when (p3) {
            "3B6" -> return infoForCode("4")
            "OH0" -> return infoForCode("5")
            "AL7", "KL7", "NL7", "WL7" -> return infoForCode("6")
            "KH8" -> return infoForCode("9")
            "FTZ" -> return infoForCode("10")
            "VU4" -> return infoForCode("11")
            "DP0" -> return infoForCode("13")
            "RA0", "RA9", "UA0", "UA9" -> return infoForCode("15")
            "ZL9" -> return infoForCode("16")
            "YV0" -> return infoForCode("17")
            "KH1" -> return infoForCode("20")
            "EA6" -> return infoForCode("21")
            "EA8" -> return infoForCode("29")
            "T31" -> return infoForCode("31")
            "EA9" -> return infoForCode("32")
            "VQ9" -> return infoForCode("33")
            "ZL7" -> return infoForCode("34")
            "TI9" -> return infoForCode("37")
            "J49", "SV9" -> return infoForCode("40")
            "FTW" -> return infoForCode("41")
            "KP5" -> return infoForCode("43")
            "J45", "SV5" -> return infoForCode("45")
            "9M6", "9M8" -> return infoForCode("46")
            "CE0" -> return infoForCode("47")
            "T32" -> return infoForCode("48")
            "R1F" -> return infoForCode("61")
            "VP9" -> return infoForCode("64")
            "HC8", "HD8" -> return infoForCode("71")
            "VP5" -> return infoForCode("89")
            "FTG" -> return infoForCode("99")
            "KH2", "NH2", "WH2" -> return infoForCode("103")
            "KG4" -> return infoForCode("105")
            "AH6", "KH6", "NH6", "WH6" -> return infoForCode("110")
            "VK0" -> return infoForCode("111")
            "KH3" -> return infoForCode("123")
            "FTJ" -> return infoForCode("124")
            "RA2", "UA2" -> return infoForCode("126")
            "FTX" -> return infoForCode("131")
            "ZL8" -> return infoForCode("133")
            "VP8" -> return infoForCode("141")
            "VU7" -> return infoForCode("142")
            "CU1", "CU2", "CU3", "CU4", "CU5", "CU6", "CU7", "CU8", "CU9" -> return infoForCode("149")
            "XX9" -> return infoForCode("152")
            "HK0" -> return infoForCode("161")
            "3B8" -> return infoForCode("165")
            "KH0", "NH0", "WH0" -> return infoForCode("166")
            "OJ0" -> return infoForCode("167")
            "VP6" -> return infoForCode("172")
            "KH4" -> return infoForCode("174")
            "3D2" -> return infoForCode("176")
            "JD1" -> return infoForCode("177")
            "SVA" -> return infoForCode("180")
            "KP1" -> return infoForCode("182")
            "3C0" -> return infoForCode("195")
            "KH5" -> return infoForCode("197")
            "ZS8" -> return infoForCode("201")
            "KP3", "KP4", "NP4", "WP4" -> return infoForCode("202")
            "4A4", "XF4" -> return infoForCode("204")
            "ZD8" -> return infoForCode("205")
            "3B9" -> return infoForCode("207")
            "CY0" -> return infoForCode("211")
            "IM0", "IS0" -> return infoForCode("225")
            "ZB2" -> return infoForCode("233")
            "4K1", "CE9", "HF0" -> return infoForCode("241")
            "1A0" -> return infoForCode("246")
            "9M0" -> return infoForCode("247")
            "ZD7" -> return infoForCode("250")
            "HB0" -> return infoForCode("251")
            "CY9" -> return infoForCode("252")
            "CT3" -> return infoForCode("256")
            "ZK3" -> return infoForCode("270")
            "ZD9" -> return infoForCode("274")
            "FTT" -> return infoForCode("276")
            "ZC4" -> return infoForCode("283")
            "KP2", "NP2", "WP2" -> return infoForCode("285")
            "KH9" -> return infoForCode("297")
            "9M2" -> return infoForCode("299")
            "T30" -> return infoForCode("301")
            "3DA" -> return infoForCode("468")
            "T33" -> return infoForCode("490")
            "BV9" -> return infoForCode("505")
            "BS7" -> return infoForCode("506")
            "H40" -> return infoForCode("507")
            "PJ2" -> return infoForCode("517")
            "PJ7" -> return infoForCode("518")
            "PJ5", "PJ6" -> return infoForCode("519")
            "PJ4" -> return infoForCode("520")
        }
    }

    if (cleanCall.length >= 2) {
        val p2 = cleanCall.substring(0, 2)
        when (p2) {
            "VA", "VB", "VC", "VD", "VE", "VF", "VG", "VO", "VY" -> return infoForCode("1")
            "T6", "YA" -> return infoForCode("3")
            "AL" -> return infoForCode("6")
            "ZA" -> return infoForCode("7")
            "EK" -> return infoForCode("14")
            "R0", "R9" -> return infoForCode("15")
            "4J", "4K" -> return infoForCode("18")
            "T8" -> return infoForCode("22")
            "3Y" -> return infoForCode("24")
            "EU", "EV", "EW" -> return infoForCode("27")
            "3C" -> return infoForCode("49")
            "4A", "4B", "4C", "XA", "XB", "XC", "XD", "XE", "XF", "XG", "XH", "XI" -> return infoForCode("50")
            "E3" -> return infoForCode("51")
            "ES" -> return infoForCode("52")
            "ET" -> return infoForCode("53")
            "RA", "RB", "RC", "RD", "RE", "RF", "RG", "RH", "RI", "RJ", "RK", "RL", "RM", "RN", "RO", "RP", "RQ", "RR", "RS", "RT", "RU", "RV", "RW", "RX", "RY", "RZ", "UA", "UB", "UC", "UD", "UE", "UF", "UG", "UH", "UI" -> return infoForCode("54")
            "C6" -> return infoForCode("60")
            "8P" -> return infoForCode("62")
            "FY" -> return infoForCode("63")
            "V3" -> return infoForCode("66")
            "ZF" -> return infoForCode("69")
            "CL", "CM", "CO" -> return infoForCode("70")
            "HI" -> return infoForCode("72")
            "HU", "YS" -> return infoForCode("74")
            "4L" -> return infoForCode("75")
            "TD", "TG" -> return infoForCode("76")
            "J3" -> return infoForCode("77")
            "HH" -> return infoForCode("78")
            "FG", "TO" -> return infoForCode("79")
            "HQ", "HR" -> return infoForCode("80")
            "6Y" -> return infoForCode("82")
            "FM" -> return infoForCode("84")
            "HT", "YN" -> return infoForCode("86")
            "HO", "HP" -> return infoForCode("88")
            "9Y", "9Z" -> return infoForCode("90")
            "P4" -> return infoForCode("91")
            "V2" -> return infoForCode("94")
            "J7" -> return infoForCode("95")
            "J6" -> return infoForCode("97")
            "J8" -> return infoForCode("98")
            "LO", "LP", "LQ", "LR", "LS", "LT", "LU", "LV", "LW" -> return infoForCode("100")
            "CP" -> return infoForCode("104")
            "GP", "GU", "MU" -> return infoForCode("106")
            "3X" -> return infoForCode("107")
            "PP", "PQ", "PR", "PS", "PT", "PU", "PV", "PW", "PX", "PY", "ZV", "ZW", "ZX", "ZY", "ZZ" -> return infoForCode("108")
            "J5" -> return infoForCode("109")
            "CA", "CB", "CC", "CD", "CE", "XQ" -> return infoForCode("112")
            "GD", "GT", "MD" -> return infoForCode("114")
            "5J", "5K", "HJ", "HK" -> return infoForCode("116")
            "JX" -> return infoForCode("118")
            "HC", "HD" -> return infoForCode("120")
            "GH", "GJ", "MJ" -> return infoForCode("122")
            "8R" -> return infoForCode("129")
            "UN", "UO", "UP", "UQ" -> return infoForCode("130")
            "ZP" -> return infoForCode("132")
            "EX" -> return infoForCode("135")
            "OA", "OB", "OC" -> return infoForCode("136")
            "6K", "6L", "6M", "6N", "DS", "DT", "HL" -> return infoForCode("137")
            "XW" -> return infoForCode("143")
            "CV", "CW", "CX" -> return infoForCode("144")
            "YL" -> return infoForCode("145")
            "LY" -> return infoForCode("146")
            "4M", "YV", "YW", "YX", "YY" -> return infoForCode("148")
            "CU" -> return infoForCode("149")
            "AX", "VH", "VI", "VJ", "VK", "VL", "VM", "VN" -> return infoForCode("150")
            "XX" -> return infoForCode("152")
            "C2" -> return infoForCode("157")
            "YJ" -> return infoForCode("158")
            "8Q" -> return infoForCode("159")
            "A3" -> return infoForCode("160")
            "FK", "TX" -> return infoForCode("162")
            "P2" -> return infoForCode("163")
            "3B" -> return infoForCode("165")
            "V7" -> return infoForCode("168")
            "FH" -> return infoForCode("169")
            "ZK", "ZL", "ZM" -> return infoForCode("170")
            "V6" -> return infoForCode("173")
            "FO" -> return infoForCode("175")
            "ER" -> return infoForCode("179")
            "C8", "C9" -> return infoForCode("181")
            "H4" -> return infoForCode("185")
            "5U" -> return infoForCode("187")
            "E6" -> return infoForCode("188")
            "5W" -> return infoForCode("190")
            "C3" -> return infoForCode("203")
            "OE" -> return infoForCode("206")
            "ON", "OO", "OP", "OQ", "OR", "OS", "OT" -> return infoForCode("209")
            "LZ" -> return infoForCode("212")
            "FS" -> return infoForCode("213")
            "TK" -> return infoForCode("214")
            "5B", "C4", "P3" -> return infoForCode("215")
            "S9" -> return infoForCode("219")
            "OU", "OV", "OW", "OZ" -> return infoForCode("221")
            "OY" -> return infoForCode("222")
            "GX", "VP", "VQ", "VS", "ZB", "ZC", "ZD", "ZE", "ZG", "ZH", "ZI", "ZJ" -> return infoForCode("223")
            "OF", "OG", "OH", "OI" -> return infoForCode("224")
            "DA", "DB", "DC", "DD", "DE", "DF", "DG", "DH", "DI", "DJ", "DK", "DL", "DM", "DN", "DO", "DP", "DQ", "DR" -> return infoForCode("230")
            "6O", "T5" -> return infoForCode("232")
            "E5" -> return infoForCode("234")
            "J4", "SV", "SW", "SX", "SY", "SZ" -> return infoForCode("236")
            "OX" -> return infoForCode("237")
            "HA", "HG" -> return infoForCode("239")
            "TF" -> return infoForCode("242")
            "EI", "EJ" -> return infoForCode("245")
            "1A" -> return infoForCode("246")
            "1S" -> return infoForCode("247")
            "V4" -> return infoForCode("249")
            "LX" -> return infoForCode("254")
            "9H" -> return infoForCode("257")
            "JW" -> return infoForCode("259")
            "3A" -> return infoForCode("260")
            "EY" -> return infoForCode("262")
            "PA", "PB", "PC", "PD", "PE", "PF", "PG", "PH", "PI" -> return infoForCode("263")
            "GI", "GN", "MI" -> return infoForCode("265")
            "LA", "LB", "LC", "LD", "LE", "LF", "LG", "LH", "LI", "LJ", "LK", "LL", "LM", "LN" -> return infoForCode("266")
            "3Z", "SN", "SO", "SP", "SQ", "SR" -> return infoForCode("269")
            "CQ", "CS", "CT" -> return infoForCode("272")
            "YO", "YP", "YQ", "YR" -> return infoForCode("275")
            "FP" -> return infoForCode("277")
            "T7" -> return infoForCode("278")
            "GM", "GS", "MS" -> return infoForCode("279")
            "EZ" -> return infoForCode("280")
            "AM", "AN", "AO", "EA", "EB", "EC", "ED", "EE", "EF", "EG", "EH" -> return infoForCode("281")
            "T2" -> return infoForCode("282")
            "7S", "8S", "SA", "SB", "SC", "SD", "SE", "SF", "SG", "SH", "SI", "SJ", "SK", "SL", "SM" -> return infoForCode("284")
            "5X" -> return infoForCode("286")
            "HB", "HE" -> return infoForCode("287")
            "EM", "EN", "EO", "UR", "US", "UT", "UU", "UV", "UW", "UX", "UY", "UZ" -> return infoForCode("288")
            "4U" -> return infoForCode("289")
            "KA", "KB", "KC", "KD", "KE", "KF", "KG", "KH", "KI", "KJ", "KK", "KL", "KM", "KN", "KO", "KP", "KQ", "KR", "KS", "KT", "KU", "KV", "KW", "KX", "KY", "KZ", "NA", "NB", "NC", "ND", "NE", "NF", "NG", "NH", "NI", "NJ", "NK", "NL", "NM", "NN", "NO", "NP", "NQ", "NR", "NS", "NT", "NU", "NV", "NW", "NX", "NY", "NZ", "WA", "WB", "WC", "WD", "WE", "WF", "WG", "WH", "WI", "WJ", "WK", "WL", "WM", "WN", "WO", "WP", "WQ", "WR", "WS", "WT", "WU", "WV", "WW", "WX", "WY", "WZ" -> return infoForCode("291")
            "UJ", "UK", "UL", "UM" -> return infoForCode("292")
            "3W", "XV" -> return infoForCode("293")
            "GC", "GW", "MW" -> return infoForCode("294")
            "HV" -> return infoForCode("295")
            "YT", "YU" -> return infoForCode("296")
            "FW" -> return infoForCode("298")
            "9M", "9W" -> return infoForCode("299")
            "S0" -> return infoForCode("302")
            "A9" -> return infoForCode("304")
            "S2" -> return infoForCode("305")
            "A5" -> return infoForCode("306")
            "TE", "TI" -> return infoForCode("308")
            "XY", "XZ" -> return infoForCode("309")
            "XU" -> return infoForCode("312")
            "4S" -> return infoForCode("315")
            "AA", "AB", "AC", "AD", "AE", "AF", "AG", "AH", "AI", "AJ", "AK", "BB", "BC", "BD", "BE", "BF", "BG", "BH", "BI", "BJ", "BK", "BL", "BM", "BN", "BO", "BP", "BQ", "BR", "BS", "BT", "BY", "BZ" -> return infoForCode("318")
            "VR" -> return infoForCode("321")
            "VU" -> return infoForCode("324")
            "YB", "YC", "YD", "YE", "YF", "YG", "YH" -> return infoForCode("327")
            "EP", "EQ" -> return infoForCode("330")
            "YI" -> return infoForCode("333")
            "4X", "4Y", "4Z" -> return infoForCode("336")
            "7J", "7K", "7L", "7M", "7N", "8J", "8K", "8L", "8M", "8N", "JA", "JB", "JC", "JD", "JE", "JF", "JG", "JH", "JI", "JJ", "JK", "JL", "JM", "JN", "JO", "JP", "JQ", "JR", "JS" -> return infoForCode("339")
            "JY" -> return infoForCode("342")
            "P5" -> return infoForCode("344")
            "V8" -> return infoForCode("345")
            "9K" -> return infoForCode("348")
            "OD" -> return infoForCode("354")
            "JT", "JU", "JV" -> return infoForCode("363")
            "9N" -> return infoForCode("369")
            "A4" -> return infoForCode("370")
            "AP" -> return infoForCode("372")
            "4D", "4E", "4F", "4G", "4H", "4I", "DU", "DV", "DW", "DX", "DY", "DZ" -> return infoForCode("375")
            "A7" -> return infoForCode("376")
            "7Z", "8Z", "HZ" -> return infoForCode("378")
            "S7" -> return infoForCode("379")
            "9V" -> return infoForCode("381")
            "J2" -> return infoForCode("382")
            "YK" -> return infoForCode("384")
            "E2", "HS" -> return infoForCode("387")
            "TA", "TB", "TC", "YM" -> return infoForCode("390")
            "A6" -> return infoForCode("391")
            "7T", "7U", "7V", "7W", "7X", "7Y" -> return infoForCode("400")
            "D2", "D3" -> return infoForCode("401")
            "A2" -> return infoForCode("402")
            "9U" -> return infoForCode("404")
            "TJ" -> return infoForCode("406")
            "TL" -> return infoForCode("408")
            "D4" -> return infoForCode("409")
            "TT" -> return infoForCode("410")
            "D6" -> return infoForCode("411")
            "TN" -> return infoForCode("412")
            "9Q", "9R", "9S", "9T" -> return infoForCode("414")
            "TY" -> return infoForCode("416")
            "TR" -> return infoForCode("420")
            "C5" -> return infoForCode("422")
            "9G" -> return infoForCode("424")
            "TU" -> return infoForCode("428")
            "5Y", "5Z" -> return infoForCode("430")
            "7P" -> return infoForCode("432")
            "EL" -> return infoForCode("434")
            "5A" -> return infoForCode("436")
            "5R", "5S" -> return infoForCode("438")
            "7Q" -> return infoForCode("440")
            "TZ" -> return infoForCode("442")
            "5T" -> return infoForCode("444")
            "CN" -> return infoForCode("446")
            "5N", "5O" -> return infoForCode("450")
            "Z2" -> return infoForCode("452")
            "FR" -> return infoForCode("453")
            "9X" -> return infoForCode("454")
            "6V", "6W", "6X" -> return infoForCode("456")
            "9L" -> return infoForCode("458")
            "ZR", "ZS", "ZT", "ZU" -> return infoForCode("462")
            "V5" -> return infoForCode("464")
            "ST" -> return infoForCode("466")
            "3D" -> return infoForCode("468")
            "5H", "5I" -> return infoForCode("470")
            "3V" -> return infoForCode("474")
            "SU" -> return infoForCode("478")
            "XT" -> return infoForCode("480")
            "9I", "9J" -> return infoForCode("482")
            "5V" -> return infoForCode("483")
            "7O" -> return infoForCode("492")
            "9A" -> return infoForCode("497")
            "S5" -> return infoForCode("499")
            "E7" -> return infoForCode("501")
            "Z3" -> return infoForCode("502")
            "OK", "OL" -> return infoForCode("503")
            "OM" -> return infoForCode("504")
            "E4" -> return infoForCode("510")
            "4W" -> return infoForCode("511")
            "4O" -> return infoForCode("514")
            "FJ" -> return infoForCode("516")
            "Z8" -> return infoForCode("521")
            "Z6" -> return infoForCode("522")
        }
    }

    if (cleanCall.length >= 1) {
        val p1 = cleanCall.substring(0, 1)
        when (p1) {
            "B" -> return infoForCode("318")
            "F" -> return infoForCode("227")
            "2", "G", "M" -> return infoForCode("223")
            "I" -> return infoForCode("248")
            "K", "N", "W" -> return infoForCode("291")
            "R" -> return infoForCode("54")
        }
    }

    return emptyMap()
}

fun getAllDxccEntityNames(): List<String> {
    return ENTITY_MAP.values.map { it.country }.distinct().sorted()
}

internal fun getAllDxccEntities(): List<DxccData> {
    return ENTITY_MAP.values.distinctBy { it.country }.sortedBy { it.country.lowercase(java.util.Locale.ROOT) }
}

fun getDxccCodeForEntity(country: String): String? {
    return ENTITY_MAP.values.firstOrNull { it.country.equals(country, ignoreCase = true) }?.dxcc
}

fun getDxccDataByCode(code: String): Map<String, String>? {
    val data = ENTITY_MAP[code] ?: return null
    return mapOf(
        "country" to data.country,
        "dxcc" to data.dxcc,
        "itu" to data.itu,
        "cq" to data.cq
    )
}

fun getDxccDataByCountry(countryName: String): Map<String, String>? {
    val norm = countryName.trim().lowercase()
    val match = ENTITY_MAP.values.firstOrNull { it.country.lowercase() == norm }
        ?: ENTITY_MAP.values.firstOrNull { it.country.lowercase().contains(norm) || norm.contains(it.country.lowercase()) }
    return match?.let {
        mapOf(
            "country" to it.country,
            "dxcc" to it.dxcc,
            "itu" to it.itu,
            "cq" to it.cq
        )
    }
}

private fun infoForCode(code: String): Map<String, String> {
    return getDxccDataByCode(code) ?: emptyMap()
}

fun getContinentForEntity(country: String, cqZone: String = "", ituZone: String = "", dxcc: String = ""): String {
    val c = country.trim().lowercase(java.util.Locale.ROOT)
    if (c.isEmpty() && cqZone.isEmpty() && ituZone.isEmpty()) return ""

    // 1. Direct country / territory name matches
    if (c.contains("antarctica") || c.contains("bouvet") || c.contains("crozet") || c.contains("amsterdam & st. paul") || c.contains("kerguelen") || c.contains("heard island")) return "Antarctica"
    
    // Europe
    if (c in listOf("aland is.", "albania", "austria", "belarus", "belgium", "bosnia-herzegovina", "bulgaria", "corsica", "crete", "croatia", "cyprus", "czech republic", "denmark", "dodecanese", "england", "estonia", "european russia", "faroe is.", "fed. rep. of germany", "finland", "france", "germany", "gibraltar", "greece", "guernsey", "hungary", "iceland", "ireland", "isle of man", "italy", "jersey", "kaliningrad", "latvia", "liechtenstein", "lithuania", "luxembourg", "malta", "moldova", "monaco", "montenegro", "netherlands", "north macedonia", "northern ireland", "norway", "poland", "portugal", "romania", "san marino", "scotland", "serbia", "slovak republic", "slovenia", "spain", "svalbard", "sweden", "switzerland", "ukraine", "vatican", "wales", "balearic is.", "ceuta & melilla") ||
        (listOf("united kingdom", "great britain", "russia", "european turkey").any { c.contains(it) } && !c.contains("asiatic"))) {
        return "Europe"
    }

    // North America
    if (c in listOf("canada", "united states", "alaska", "hawaii", "mexico", "anguilla", "antigua & barbuda", "aruba", "bahamas", "barbados", "belize", "bermuda", "bonaire", "british virgin is.", "cayman is.", "costa rica", "cuba", "curacao", "dominica", "dominican republic", "el salvador", "greenland", "grenada", "guadeloupe", "guatemala", "haiti", "honduras", "jamaica", "martinique", "montserrat", "nicaragua", "panama", "puerto rico", "saint barthelemy", "saint kitts & nevis", "saint lucia", "saint martin", "saint pierre & miquelon", "saint vincent", "sint maarten", "trinidad & tobago", "turks & caicos is.", "virgin islands")) {
        return "North America"
    }

    // South America
    if (c in listOf("argentina", "bolivia", "brazil", "chile", "colombia", "ecuador", "french guiana", "guyana", "paraguay", "peru", "suriname", "uruguay", "venezuela", "falkland is.", "galapagos is.", "easter i.", "fernando de noronha")) {
        return "South America"
    }

    // Oceania
    if (c in listOf("australia", "new zealand", "american samoa", "cook is.", "fiji", "french polynesia", "guam", "kiribati", "marshall is.", "micronesia", "nauru", "new caledonia", "niue", "northern mariana is.", "palau", "papua new guinea", "pitcairn is.", "samoa", "solomon is.", "tonga", "tuvalu", "vanuatu", "wallis & futuna", "wake i.", "midway i.", "christmas i.", "cocos (keeling) is.", "norfolk i.", "tokelau")) {
        return "Oceania"
    }

    // Africa
    if (c in listOf("algeria", "angola", "benin", "botswana", "burkina faso", "burundi", "cameroon", "cape verde", "central african republic", "chad", "comoros", "congo", "cote d'ivoire", "dem. rep. of congo", "djibouti", "egypt", "equatorial guinea", "eritrea", "eswatini", "ethiopia", "gabon", "gambia", "ghana", "guinea", "guinea-bissau", "kenya", "lesotho", "liberia", "libya", "madagascar", "malawi", "mali", "mauritania", "mauritius", "morocco", "mozambique", "namibia", "niger", "nigeria", "rwanda", "sao tome & principe", "senegal", "seychelles", "sierra leone", "somalia", "south africa", "south sudan", "sudan", "tanzania", "togo", "tunisia", "uganda", "zambia", "zimbabwe", "canary is.", "madeira is.", "reunion", "saint helena")) {
        return "Africa"
    }

    // Asia
    if (c in listOf("afghanistan", "armenia", "azerbaijan", "bahrain", "bangladesh", "bhutan", "brunei", "cambodia", "china", "cyprus", "georgia", "hong kong", "india", "indonesia", "iran", "iraq", "israel", "japan", "jordan", "kazakhstan", "kuwait", "kyrgyzstan", "laos", "lebanon", "macao", "malaysia", "maldives", "mongolia", "myanmar", "nepal", "north korea", "oman", "pakistan", "palestine", "philippines", "qatar", "saudi arabia", "singapore", "south korea", "sri lanka", "syria", "taiwan", "tajikistan", "thailand", "timor-leste", "turkey", "turkmenistan", "united arab emirates", "uzbekistan", "vietnam", "yemen", "asiatic russia")) {
        return "Asia"
    }

    // 2. Fallback to CQ zone
    val cq = cqZone.toIntOrNull()
    if (cq != null) {
        when (cq) {
            in 1..8 -> return "North America"
            in 9..12 -> return "South America"
            13 -> return if (ituZone.toIntOrNull() == 67) "Antarctica" else "South America"
            14, 15, 16 -> return "Europe"
            17, 18, 19, 21, 22, 23, 24, 25, 26 -> return "Asia"
            20 -> return if (ituZone.toIntOrNull() in listOf(28, 39)) "Europe" else "Asia"
            27, 28, 29, 30, 31, 32 -> return "Oceania"
            in 33..39 -> return "Africa"
        }
    }

    // 3. Fallback to ITU zone
    val itu = ituZone.toIntOrNull()
    if (itu != null) {
        when (itu) {
            67, 68 -> return "Antarctica"
            in 1..12 -> return "North America"
            in 13..16 -> return "South America"
            in 17..20, 27, 28, 29 -> return "Europe"
            in 21..26, in 30..35, in 40..45, in 49..52 -> return "Asia"
            in 36..39, in 46..48, in 53..57 -> return "Africa"
            in 58..66 -> return "Oceania"
        }
    }

    return ""
}
