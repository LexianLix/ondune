package app.ondune.music.core.player

/**
 * Curated 10-band AutoEQ headphone & IEM calibration catalog aligned to the Harman target
 * across [OnduneDspAudioProcessor.CUSTOM_BAND_FREQS_HZ] (31, 62, 125, 250, 500, 1k, 2k, 4k, 8k, 16k Hz).
 */
data class AutoEqProfile(
    val id: String,
    val brand: String,
    val model: String,
    val target: String,
    val gainsDb: List<Float>,
    val matchKeywords: List<String> = emptyList(),
) {
    val displayName: String get() = "$brand $model".trim()
}

object AutoEqCatalog {
    val profiles: List<AutoEqProfile> = listOf(
        AutoEqProfile(
            id = "harman_2019",
            brand = "Harman",
            model = "2019 参考曲线",
            target = "Harman Over-Ear",
            gainsDb = listOf(3.0f, 2.2f, 0.6f, -0.4f, 0.0f, 0.5f, 1.4f, 1.8f, 0.9f, 0.2f),
            matchKeywords = listOf("harman"),
        ),
        AutoEqProfile(
            id = "airpods_pro_2",
            brand = "Apple",
            model = "AirPods Pro 2",
            target = "Harman IE",
            gainsDb = listOf(1.8f, 1.4f, 0.4f, -0.6f, -0.5f, 0.4f, 1.3f, 2.2f, 1.6f, 1.1f),
            matchKeywords = listOf("airpods pro"),
        ),
        AutoEqProfile(
            id = "airpods_4",
            brand = "Apple",
            model = "AirPods 3 / 4",
            target = "Harman IE",
            gainsDb = listOf(3.6f, 2.8f, 1.2f, -0.5f, -0.8f, 0.2f, 1.2f, 1.8f, 1.4f, 0.8f),
            matchKeywords = listOf("airpods"),
        ),
        AutoEqProfile(
            id = "airpods_max",
            brand = "Apple",
            model = "AirPods Max",
            target = "Harman OE",
            gainsDb = listOf(1.2f, 0.8f, -0.4f, -0.8f, 0.2f, 0.6f, 1.5f, 2.4f, 1.8f, 0.8f),
            matchKeywords = listOf("airpods max"),
        ),
        AutoEqProfile(
            id = "sony_wh1000xm5",
            brand = "Sony",
            model = "WH-1000XM5",
            target = "Harman OE",
            gainsDb = listOf(-1.8f, -2.4f, -2.8f, -1.6f, 0.4f, 1.2f, 2.2f, 2.8f, 1.6f, 0.9f),
            matchKeywords = listOf("wh-1000xm5", "1000xm5", "xm5"),
        ),
        AutoEqProfile(
            id = "sony_wf1000xm5",
            brand = "Sony",
            model = "WF-1000XM5",
            target = "Harman IE",
            gainsDb = listOf(-0.6f, -1.2f, -1.5f, -0.8f, 0.3f, 0.9f, 1.8f, 2.5f, 1.9f, 1.2f),
            matchKeywords = listOf("wf-1000xm5"),
        ),
        AutoEqProfile(
            id = "sony_wh1000xm4",
            brand = "Sony",
            model = "WH-1000XM4",
            target = "Harman OE",
            gainsDb = listOf(-2.5f, -3.2f, -3.4f, -1.8f, 0.5f, 1.4f, 2.6f, 3.0f, 1.8f, 1.0f),
            matchKeywords = listOf("wh-1000xm4", "1000xm4", "xm4"),
        ),
        AutoEqProfile(
            id = "moondrop_aria_2",
            brand = "水月雨",
            model = "Aria 2",
            target = "VDSF / Harman",
            gainsDb = listOf(0.8f, 0.5f, -0.3f, -0.4f, 0.0f, 0.3f, -0.4f, 0.6f, 1.2f, 0.8f),
            matchKeywords = listOf("aria", "moondrop"),
        ),
        AutoEqProfile(
            id = "moondrop_kato",
            brand = "水月雨",
            model = "Kato",
            target = "VDSF Reference",
            gainsDb = listOf(1.2f, 0.8f, 0.0f, -0.3f, 0.0f, 0.2f, -0.6f, 0.4f, 1.0f, 0.6f),
            matchKeywords = listOf("kato"),
        ),
        AutoEqProfile(
            id = "moondrop_chu_2",
            brand = "水月雨",
            model = "竹 Chu II",
            target = "Harman IE",
            gainsDb = listOf(1.0f, 0.4f, -0.6f, -0.8f, 0.2f, 0.5f, 0.2f, -0.4f, 0.8f, 1.0f),
            matchKeywords = listOf("chu"),
        ),
        AutoEqProfile(
            id = "sennheiser_hd650",
            brand = "Sennheiser",
            model = "HD 650 / 6XX",
            target = "Harman OE",
            gainsDb = listOf(4.2f, 2.8f, 0.6f, -1.2f, -0.6f, 0.0f, 0.4f, 1.4f, 1.8f, 1.5f),
            matchKeywords = listOf("hd 650", "hd650", "hd 6xx"),
        ),
        AutoEqProfile(
            id = "sennheiser_ie200",
            brand = "Sennheiser",
            model = "IE 200",
            target = "Harman IE",
            gainsDb = listOf(2.4f, 1.6f, 0.4f, -0.6f, -0.2f, 0.5f, 1.4f, 0.8f, -0.8f, 0.6f),
            matchKeywords = listOf("ie 200", "ie200"),
        ),
        AutoEqProfile(
            id = "sennheiser_momentum_4",
            brand = "Sennheiser",
            model = "Momentum 4",
            target = "Harman OE",
            gainsDb = listOf(-1.6f, -2.0f, -1.8f, -0.8f, 0.4f, 0.8f, 1.5f, 1.8f, 1.2f, 0.5f),
            matchKeywords = listOf("momentum 4", "m4ae"),
        ),
        AutoEqProfile(
            id = "huawei_freebuds_pro_3",
            brand = "华为",
            model = "FreeBuds Pro 3",
            target = "Harman IE",
            gainsDb = listOf(-0.4f, -0.8f, -1.0f, -0.4f, 0.3f, 0.7f, 1.2f, 1.5f, 1.0f, 0.6f),
            matchKeywords = listOf("freebuds"),
        ),
        AutoEqProfile(
            id = "xiaomi_buds_4_pro",
            brand = "小米",
            model = "Buds 4 / 5 Pro",
            target = "Harman IE",
            gainsDb = listOf(-0.8f, -1.2f, -1.4f, -0.6f, 0.4f, 0.9f, 1.6f, 1.8f, 1.1f, 0.7f),
            matchKeywords = listOf("xiaomi buds", "redmi buds", "buds 4", "buds 5"),
        ),
        AutoEqProfile(
            id = "edifier_neobuds_pro2",
            brand = "漫步者",
            model = "NeoBuds Pro 2",
            target = "Harman IE",
            gainsDb = listOf(-1.2f, -1.6f, -1.2f, -0.5f, 0.4f, 0.8f, 1.2f, 0.8f, -0.4f, 0.4f),
            matchKeywords = listOf("neobuds", "edifier"),
        ),
        AutoEqProfile(
            id = "edifier_w820nb",
            brand = "漫步者",
            model = "W820NB Plus",
            target = "Harman OE",
            gainsDb = listOf(-1.5f, -2.2f, -2.0f, -1.0f, 0.5f, 1.2f, 1.9f, 2.2f, 1.4f, 0.8f),
            matchKeywords = listOf("w820nb"),
        ),
        AutoEqProfile(
            id = "bose_qc_ultra",
            brand = "Bose",
            model = "QC Ultra",
            target = "Harman OE",
            gainsDb = listOf(-1.4f, -1.8f, -1.6f, -0.8f, 0.3f, 1.0f, 1.8f, 2.0f, 1.2f, 0.6f),
            matchKeywords = listOf("bose", "qc ultra", "quietcomfort"),
        ),
        AutoEqProfile(
            id = "samsung_buds2_pro",
            brand = "Samsung",
            model = "Galaxy Buds2 Pro",
            target = "Harman IE",
            gainsDb = listOf(0.4f, 0.2f, -0.4f, -0.5f, 0.0f, 0.4f, 0.6f, 0.4f, -0.8f, 0.2f),
            matchKeywords = listOf("galaxy buds", "buds2", "buds3"),
        ),
        AutoEqProfile(
            id = "beats_studio_pro",
            brand = "Beats",
            model = "Studio Pro",
            target = "Harman OE",
            gainsDb = listOf(1.2f, 0.6f, -0.8f, -1.2f, 0.2f, 0.8f, 1.6f, 2.1f, 1.4f, 0.8f),
            matchKeywords = listOf("beats"),
        ),
    )

    fun findById(id: String?): AutoEqProfile? = id?.let { key -> profiles.firstOrNull { it.id == key } }

    fun search(query: String): List<AutoEqProfile> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return profiles
        return profiles.filter { p ->
            p.brand.lowercase().contains(q) ||
                p.model.lowercase().contains(q) ||
                p.displayName.lowercase().contains(q) ||
                p.matchKeywords.any { it.contains(q) }
        }
    }

    /**
     * Suggests a matching AutoEQ profile from a connected Bluetooth/USB device's product name.
     */
    fun autoMatchDeviceName(deviceName: String?): AutoEqProfile? {
        val clean = deviceName?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
        // Prefer more specific keyword matches first (longer keyword wins)
        var best: AutoEqProfile? = null
        var bestLen = 0
        for (profile in profiles) {
            for (kw in profile.matchKeywords) {
                if (clean.contains(kw) && kw.length > bestLen) {
                    best = profile
                    bestLen = kw.length
                }
            }
        }
        return best
    }
}
