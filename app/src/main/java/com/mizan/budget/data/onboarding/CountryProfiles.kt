package com.mizan.budget.data.onboarding

data class CountryProfile(
    val code: String,
    val name: String,
    val flagEmoji: String,
    val currencyCode: String,
    val currencySymbol: String,
    val symbolIsPrefix: Boolean,
    val defaultBankName: String,
    val defaultWeeklyCardName: String,
    val defaultVaultsLabel: String,
    val defaultCity: String,
    val sampleStores: List<String>,
    val defaultIncomeSample: Double
)

object CountryProfiles {
    val all: List<CountryProfile> = listOf(
        CountryProfile(
            code = "EG",
            name = "Egypt",
            flagEmoji = "\uD83C\uDDEA\uD83C\uDDEC",
            currencyCode = "EGP",
            currencySymbol = "EGP",
            symbolIsPrefix = false,
            defaultBankName = "Bank",
            defaultWeeklyCardName = "Telda",
            defaultVaultsLabel = "Telda Spaces",
            defaultCity = "Cairo",
            sampleStores = listOf("Carrefour", "Spinneys", "Local Farargy & Khodary"),
            defaultIncomeSample = 17000.0
        ),
        CountryProfile(
            code = "AE",
            name = "United Arab Emirates",
            flagEmoji = "\uD83C\uDDE6\uD83C\uDDEA",
            currencyCode = "AED",
            currencySymbol = "AED",
            symbolIsPrefix = false,
            defaultBankName = "Bank",
            defaultWeeklyCardName = "Wio Card",
            defaultVaultsLabel = "Saving Spaces",
            defaultCity = "Dubai",
            sampleStores = listOf("Carrefour", "Lulu", "Viva", "Spinneys"),
            defaultIncomeSample = 12000.0
        ),
        CountryProfile(
            code = "SA",
            name = "Saudi Arabia",
            flagEmoji = "\uD83C\uDDF8\uD83C\uDDE6",
            currencyCode = "SAR",
            currencySymbol = "SAR",
            symbolIsPrefix = false,
            defaultBankName = "Bank",
            defaultWeeklyCardName = "stc pay Card",
            defaultVaultsLabel = "Saving Pots",
            defaultCity = "Riyadh",
            sampleStores = listOf("Panda", "Lulu", "Danube", "Othaim"),
            defaultIncomeSample = 10000.0
        ),
        CountryProfile(
            code = "GB",
            name = "United Kingdom",
            flagEmoji = "\uD83C\uDDEC\uD83C\uDDE7",
            currencyCode = "GBP",
            currencySymbol = "£",
            symbolIsPrefix = true,
            defaultBankName = "Main Bank",
            defaultWeeklyCardName = "Monzo",
            defaultVaultsLabel = "Monzo Pots",
            defaultCity = "London",
            sampleStores = listOf("Aldi", "Lidl", "Tesco", "Sainsbury's"),
            defaultIncomeSample = 2600.0
        ),
        CountryProfile(
            code = "US",
            name = "United States",
            flagEmoji = "\uD83C\uDDFA\uD83C\uDDF8",
            currencyCode = "USD",
            currencySymbol = "$",
            symbolIsPrefix = true,
            defaultBankName = "Checking",
            defaultWeeklyCardName = "Spending Card",
            defaultVaultsLabel = "Savings Buckets",
            defaultCity = "Austin",
            sampleStores = listOf("Trader Joe's", "Aldi", "Walmart", "Costco"),
            defaultIncomeSample = 4200.0
        ),
        CountryProfile(
            code = "EU",
            name = "Eurozone",
            flagEmoji = "\uD83C\uDDEA\uD83C\uDDFA",
            currencyCode = "EUR",
            currencySymbol = "€",
            symbolIsPrefix = true,
            defaultBankName = "Main Bank",
            defaultWeeklyCardName = "Revolut",
            defaultVaultsLabel = "Revolut Pockets",
            defaultCity = "Amsterdam",
            sampleStores = listOf("Lidl", "Aldi", "Carrefour"),
            defaultIncomeSample = 2800.0
        ),
        CountryProfile(
            code = "DE",
            name = "Germany",
            flagEmoji = "\uD83C\uDDE9\uD83C\uDDEA",
            currencyCode = "EUR",
            currencySymbol = "€",
            symbolIsPrefix = true,
            defaultBankName = "Girokonto",
            defaultWeeklyCardName = "N26 Card",
            defaultVaultsLabel = "Spaces",
            defaultCity = "Berlin",
            sampleStores = listOf("Aldi", "Lidl", "REWE", "Edeka"),
            defaultIncomeSample = 2900.0
        ),
        CountryProfile(
            code = "CA",
            name = "Canada",
            flagEmoji = "\uD83C\uDDE8\uD83C\uDDE6",
            currencyCode = "CAD",
            currencySymbol = "C$",
            symbolIsPrefix = true,
            defaultBankName = "Chequing",
            defaultWeeklyCardName = "Wealthsimple Card",
            defaultVaultsLabel = "Savings Vaults",
            defaultCity = "Toronto",
            sampleStores = listOf("No Frills", "Walmart", "FreshCo"),
            defaultIncomeSample = 4000.0
        ),
        CountryProfile(
            code = "IN",
            name = "India",
            flagEmoji = "\uD83C\uDDEE\uD83C\uDDF3",
            currencyCode = "INR",
            currencySymbol = "₹",
            symbolIsPrefix = true,
            defaultBankName = "Bank",
            defaultWeeklyCardName = "UPI Card",
            defaultVaultsLabel = "Savings Jars",
            defaultCity = "Bengaluru",
            sampleStores = listOf("DMart", "Blinkit", "Local Mandi"),
            defaultIncomeSample = 80000.0
        ),
        CountryProfile(
            code = "TR",
            name = "Turkey",
            flagEmoji = "\uD83C\uDDF9\uD83C\uDDF7",
            currencyCode = "TRY",
            currencySymbol = "₺",
            symbolIsPrefix = true,
            defaultBankName = "Bank",
            defaultWeeklyCardName = "Papara Card",
            defaultVaultsLabel = "Savings Vaults",
            defaultCity = "Istanbul",
            sampleStores = listOf("BİM", "A101", "Migros", "Local Pazar"),
            defaultIncomeSample = 45000.0
        ),
        CountryProfile(
            code = "AU",
            name = "Australia",
            flagEmoji = "\uD83C\uDDE6\uD83C\uDDFA",
            currencyCode = "AUD",
            currencySymbol = "A$",
            symbolIsPrefix = true,
            defaultBankName = "Everyday Bank",
            defaultWeeklyCardName = "Up Card",
            defaultVaultsLabel = "Up Savers",
            defaultCity = "Melbourne",
            sampleStores = listOf("Aldi", "Woolworths", "Coles"),
            defaultIncomeSample = 5000.0
        ),
        CountryProfile(
            code = "MA",
            name = "Morocco",
            flagEmoji = "\uD83C\uDDF2\uD83C\uDDE6",
            currencyCode = "MAD",
            currencySymbol = "MAD",
            symbolIsPrefix = false,
            defaultBankName = "Bank",
            defaultWeeklyCardName = "CIH Card",
            defaultVaultsLabel = "Savings Vaults",
            defaultCity = "Casablanca",
            sampleStores = listOf("Marjane", "Bim", "Local Souk"),
            defaultIncomeSample = 8000.0
        ),
        CountryProfile(
            code = "CUSTOM",
            name = "Other Country",
            flagEmoji = "\uD83C\uDF0D",
            currencyCode = "USD",
            currencySymbol = "$",
            symbolIsPrefix = true,
            defaultBankName = "Main Bank",
            defaultWeeklyCardName = "Weekly Card",
            defaultVaultsLabel = "Savings Vaults",
            defaultCity = "",
            sampleStores = listOf("Local Supermarket"),
            defaultIncomeSample = 2000.0
        )
    )

    private val customProfile: CountryProfile = all.last()

    private val prefixSymbols = setOf(
        "$", "£", "€", "₹", "₺", "C$", "A$", "US$", "NZ$", "S$", "HK$",
        "R$", "¥", "₩", "₪", "₱", "฿", "₫", "₴", "₦", "zł", "CHF"
    )

    private val suffixCurrencyCodes = setOf(
        "EGP", "AED", "SAR", "MAD", "KWD", "QAR", "BHD", "OMR", "JOD",
        "LBP", "TND", "DZD", "IQD", "LYD", "SDG", "PKR", "BDT", "LKR",
        "SEK", "NOK", "DKK", "PLN", "CZK", "HUF", "RON", "ZAR"
    )

    fun byCode(code: String): CountryProfile {
        val normalized = code.trim()
        return all.firstOrNull { it.code.equals(normalized, ignoreCase = true) } ?: customProfile
    }

    fun isPrefixSymbol(currencyCode: String, currencySymbol: String): Boolean {
        val sym = currencySymbol.trim()
        val code = currencyCode.trim().uppercase()
        if (sym.isEmpty()) {
            val matched = all.firstOrNull { it.currencyCode.equals(code, ignoreCase = true) }
            return matched?.symbolIsPrefix ?: (code !in suffixCurrencyCodes)
        }
        if (sym in prefixSymbols) return true
        if (sym.equals(code, ignoreCase = true)) {
            val matched = all.firstOrNull { it.currencyCode.equals(code, ignoreCase = true) }
            return matched?.symbolIsPrefix ?: false
        }
        // Short non-alphabetic glyph symbols (e.g. $, £, €, ₹, ₺) are prefixes; 3-letter ISO codes are suffixes.
        val isIsoLike = sym.length == 3 && sym.all { it.isLetter() && it.isUpperCase() }
        if (isIsoLike) return false
        return sym.any { !it.isLetterOrDigit() }
    }
}
