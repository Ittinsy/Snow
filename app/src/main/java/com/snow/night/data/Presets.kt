package com.snow.night.data

import java.time.ZoneId
import java.util.Locale

data class Country(val code: String, val name: String, val lang: String, val timezone: String)

object Presets {
    val COUNTRIES = listOf(
        Country("US", "United States", "en-US", "America/New_York"),
        Country("CA", "Canada", "en-CA", "America/Toronto"),
        Country("GB", "United Kingdom", "en-GB", "Europe/London"),
        Country("IE", "Ireland", "en-IE", "Europe/Dublin"),
        Country("AU", "Australia", "en-AU", "Australia/Sydney"),
        Country("NZ", "New Zealand", "en-NZ", "Pacific/Auckland"),
        Country("ZA", "South Africa", "en-ZA", "Africa/Johannesburg"),
        Country("NG", "Nigeria", "en-NG", "Africa/Lagos"),
        Country("KE", "Kenya", "en-KE", "Africa/Nairobi"),
        Country("IN", "India", "en-IN", "Asia/Kolkata"),
        Country("SG", "Singapore", "en-SG", "Asia/Singapore"),
        Country("PH", "Philippines", "en-PH", "Asia/Manila"),
        Country("DE", "Germany", "de-DE", "Europe/Berlin"),
        Country("AT", "Austria", "de-AT", "Europe/Vienna"),
        Country("CH", "Switzerland", "de-CH", "Europe/Zurich"),
        Country("FR", "France", "fr-FR", "Europe/Paris"),
        Country("BE", "Belgium", "nl-BE", "Europe/Brussels"),
        Country("NL", "Netherlands", "nl-NL", "Europe/Amsterdam"),
        Country("ES", "Spain", "es-ES", "Europe/Madrid"),
        Country("PT", "Portugal", "pt-PT", "Europe/Lisbon"),
        Country("IT", "Italy", "it-IT", "Europe/Rome"),
        Country("SE", "Sweden", "sv-SE", "Europe/Stockholm"),
        Country("NO", "Norway", "nb-NO", "Europe/Oslo"),
        Country("DK", "Denmark", "da-DK", "Europe/Copenhagen"),
        Country("FI", "Finland", "fi-FI", "Europe/Helsinki"),
        Country("PL", "Poland", "pl-PL", "Europe/Warsaw"),
        Country("CZ", "Czechia", "cs-CZ", "Europe/Prague"),
        Country("HU", "Hungary", "hu-HU", "Europe/Budapest"),
        Country("RO", "Romania", "ro-RO", "Europe/Bucharest"),
        Country("GR", "Greece", "el-GR", "Europe/Athens"),
        Country("TR", "Turkey", "tr-TR", "Europe/Istanbul"),
        Country("UA", "Ukraine", "uk-UA", "Europe/Kyiv"),
        Country("RU", "Russia", "ru-RU", "Europe/Moscow"),
        Country("IL", "Israel", "he-IL", "Asia/Jerusalem"),
        Country("SA", "Saudi Arabia", "ar-SA", "Asia/Riyadh"),
        Country("AE", "United Arab Emirates", "ar-AE", "Asia/Dubai"),
        Country("EG", "Egypt", "ar-EG", "Africa/Cairo"),
        Country("PK", "Pakistan", "ur-PK", "Asia/Karachi"),
        Country("BD", "Bangladesh", "bn-BD", "Asia/Dhaka"),
        Country("TH", "Thailand", "th-TH", "Asia/Bangkok"),
        Country("VN", "Vietnam", "vi-VN", "Asia/Ho_Chi_Minh"),
        Country("ID", "Indonesia", "id-ID", "Asia/Jakarta"),
        Country("MY", "Malaysia", "ms-MY", "Asia/Kuala_Lumpur"),
        Country("JP", "Japan", "ja-JP", "Asia/Tokyo"),
        Country("KR", "South Korea", "ko-KR", "Asia/Seoul"),
        Country("TW", "Taiwan", "zh-TW", "Asia/Taipei"),
        Country("HK", "Hong Kong", "zh-HK", "Asia/Hong_Kong"),
        Country("CN", "China", "zh-CN", "Asia/Shanghai"),
        Country("MX", "Mexico", "es-MX", "America/Mexico_City"),
        Country("CO", "Colombia", "es-CO", "America/Bogota"),
        Country("CR", "Costa Rica", "es-CR", "America/Costa_Rica"),
        Country("CL", "Chile", "es-CL", "America/Santiago"),
        Country("AR", "Argentina", "es-AR", "America/Argentina/Buenos_Aires"),
        Country("BR", "Brazil", "pt-BR", "America/Sao_Paulo"),
    )

    private val REGIONS = setOf(
        "Africa", "America", "Antarctica", "Arctic", "Asia",
        "Atlantic", "Australia", "Europe", "Indian", "Pacific",
    )

    val TIMEZONES: List<String> by lazy {
        (ZoneId.getAvailableZoneIds().filter { it.contains('/') && it.substringBefore('/') in REGIONS } +
            COUNTRIES.map { it.timezone })
            .distinct()
            .sorted()
    }

    val LANGS: List<String> by lazy { COUNTRIES.map { it.lang }.distinct().sorted() }

    fun langLabel(code: String): String {
        val name = try {
            Locale.forLanguageTag(code).getDisplayName(Locale.ENGLISH)
        } catch (e: Exception) {
            ""
        }
        return if (name.isBlank() || name == code) code else "$name  $code"
    }

    fun countryName(code: String): String =
        COUNTRIES.firstOrNull { it.code == code }?.name ?: "Custom"
}
