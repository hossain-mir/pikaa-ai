package com.example.data

import android.content.Context
import android.telephony.TelephonyManager
import java.util.Locale

data class CountryInfo(
    val isoCode: String,
    val name: String,
    val dialCode: String,
    val flagEmoji: String,
    val exampleFormat: String
)

object CountryHelper {
    val ALL_COUNTRIES = listOf(
        CountryInfo("US", "United States", "+1", "🇺🇸", "202 555 0123"),
        CountryInfo("GB", "United Kingdom", "+44", "🇬🇧", "7911 123456"),
        CountryInfo("CA", "Canada", "+1", "🇨🇦", "416 555 0123"),
        CountryInfo("AU", "Australia", "+61", "🇦🇺", "412 345 678"),
        CountryInfo("AE", "United Arab Emirates", "+971", "🇦🇪", "50 123 4567"),
        CountryInfo("SA", "Saudi Arabia", "+966", "🇸🇦", "50 123 4567"),
        CountryInfo("BD", "Bangladesh", "+880", "🇧🇩", "1712 345678"),
        CountryInfo("IN", "India", "+91", "🇮🇳", "98765 43210"),
        CountryInfo("PK", "Pakistan", "+92", "🇵🇰", "300 1234567"),
        CountryInfo("DE", "Germany", "+49", "🇩🇪", "151 23456789"),
        CountryInfo("FR", "France", "+33", "🇫🇷", "6 12 34 56 78"),
        CountryInfo("IT", "Italy", "+39", "🇮🇹", "312 345 6789"),
        CountryInfo("ES", "Spain", "+34", "🇪🇸", "612 345 678"),
        CountryInfo("BR", "Brazil", "+55", "🇧🇷", "11 91234 5678"),
        CountryInfo("MX", "Mexico", "+52", "🇲🇽", "55 1234 5678"),
        CountryInfo("MY", "Malaysia", "+60", "🇲🇾", "12 345 6789"),
        CountryInfo("SG", "Singapore", "+65", "🇸🇬", "8123 4567"),
        CountryInfo("JP", "Japan", "+81", "🇯🇵", "90 1234 5678"),
        CountryInfo("KR", "South Korea", "+82", "🇰🇷", "10 1234 5678"),
        CountryInfo("NG", "Nigeria", "+234", "🇳🇬", "803 123 4567"),
        CountryInfo("ZA", "South Africa", "+27", "🇿🇦", "82 123 4567"),
        CountryInfo("KE", "Kenya", "+254", "🇰🇪", "712 345678"),
        CountryInfo("TR", "Turkey", "+90", "🇹🇷", "501 234 5678"),
        CountryInfo("EG", "Egypt", "+20", "🇪🇬", "100 123 4567"),
        CountryInfo("ID", "Indonesia", "+62", "🇮🇩", "812 3456 789"),
        CountryInfo("PH", "Philippines", "+63", "🇵🇭", "917 123 4567"),
        CountryInfo("TH", "Thailand", "+66", "🇹🇭", "81 234 5678"),
        CountryInfo("VN", "Vietnam", "+84", "🇻🇳", "91 234 5678"),
        CountryInfo("NL", "Netherlands", "+31", "🇳🇱", "6 12345678"),
        CountryInfo("SE", "Sweden", "+46", "🇸🇪", "70 123 4567"),
        CountryInfo("NO", "Norway", "+47", "🇳🇴", "412 34 567"),
        CountryInfo("DK", "Denmark", "+45", "🇩🇰", "20 12 34 56"),
        CountryInfo("FI", "Finland", "+358", "🇫🇮", "40 123 4567"),
        CountryInfo("CH", "Switzerland", "+41", "🇨🇭", "79 123 45 67"),
        CountryInfo("AT", "Austria", "+43", "🇦🇹", "664 1234567"),
        CountryInfo("BE", "Belgium", "+32", "🇧🇪", "470 12 34 56"),
        CountryInfo("PL", "Poland", "+48", "🇵🇱", "512 345 678"),
        CountryInfo("UA", "Ukraine", "+380", "🇺🇦", "50 123 4567"),
        CountryInfo("NZ", "New Zealand", "+64", "🇳🇿", "21 123 4567"),
        CountryInfo("IE", "Ireland", "+353", "🇮🇪", "83 123 4567"),
        CountryInfo("AR", "Argentina", "+54", "🇦🇷", "9 11 1234 5678"),
        CountryInfo("CL", "Chile", "+56", "🇨🇱", "9 1234 5678"),
        CountryInfo("CO", "Colombia", "+57", "🇨🇴", "300 123 4567"),
        CountryInfo("PE", "Peru", "+51", "🇵🇪", "912 345 678"),
        CountryInfo("QA", "Qatar", "+974", "🇶🇦", "3312 3456"),
        CountryInfo("KW", "Kuwait", "+965", "🇰🇼", "9123 4567"),
        CountryInfo("OM", "Oman", "+968", "🇴🇲", "9123 4567"),
        CountryInfo("BH", "Bahrain", "+973", "🇧🇭", "3912 3456")
    ).sortedBy { it.name }

    val DEFAULT_COUNTRY = ALL_COUNTRIES.firstOrNull { it.isoCode == "US" } ?: ALL_COUNTRIES[0]

    fun detectDefaultCountry(context: Context): CountryInfo {
        try {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            val simCountry = tm?.simCountryIso?.uppercase()
            if (!simCountry.isNull_or_empty()) {
                ALL_COUNTRIES.firstOrNull { it.isoCode == simCountry }?.let { return it }
            }
            val networkCountry = tm?.networkCountryIso?.uppercase()
            if (!networkCountry.isNull_or_empty()) {
                ALL_COUNTRIES.firstOrNull { it.isoCode == networkCountry }?.let { return it }
            }
            val localeCountry = Locale.getDefault().country?.uppercase()
            if (!localeCountry.isNullOrEmpty()) {
                ALL_COUNTRIES.firstOrNull { it.isoCode == localeCountry }?.let { return it }
            }
        } catch (_: Exception) {}
        return DEFAULT_COUNTRY
    }

    private fun String?.isNull_or_empty(): Boolean = this == null || this.trim().isEmpty()

    fun cleanDigits(raw: String): String {
        return raw.filter { it.isDigit() }
    }

    fun formatE164(dialCode: String, rawDigits: String): String {
        val clean = cleanDigits(rawDigits)
        val cleanDial = if (dialCode.startsWith("+")) dialCode else "+$dialCode"
        return "$cleanDial$clean"
    }

    fun findByDialCode(dialCode: String): CountryInfo? {
        val clean = if (dialCode.startsWith("+")) dialCode else "+$dialCode"
        return ALL_COUNTRIES.firstOrNull { it.dialCode == clean }
    }
}
