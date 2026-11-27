package com.mizan.budget.data.csv

import com.mizan.budget.data.local.PocketGroup
import com.mizan.budget.data.local.TxType
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class CsvFileKind {
    TRANSACTIONS,
    BUDGET_PLAN,
    GROCERY_PLAN,
    UNKNOWN
}

data class ParsedCsvTransaction(
    val externalId: String?,
    val timestampMillis: Long,
    val title: String,
    val categoryName: String,
    val accountName: String,
    val toAccountName: String?,
    val amount: Double,
    val type: String,
    val note: String,
    val currency: String
)

data class ParsedBudgetCategory(
    val pocketGroup: String,
    val categoryName: String,
    val monthlyBudget: Double,
    val ruleNote: String
)

data class ParsedBudgetPlan(
    val monthlyIncome: Double?,
    val rentAmount: Double?,
    val savingsGoal: Double?,
    val categories: List<ParsedBudgetCategory>
)

data class ParsedGroceryItem(
    val name: String,
    val store: String,
    val weekNumber: Int, // 0 = Every Week Core, 1..4 = Specific Week
    val quantityLabel: String,
    val unitPrice: Double
)

data class UniversalCsvResult(
    val kind: CsvFileKind,
    val formatDetected: String,
    val transactions: List<ParsedCsvTransaction> = emptyList(),
    val budgetPlan: ParsedBudgetPlan? = null,
    val groceryItems: List<ParsedGroceryItem> = emptyList(),
    val skippedRows: Int = 0
)

data class CsvParseResult(
    val formatDetected: String,
    val transactions: List<ParsedCsvTransaction>,
    val skippedRows: Int
)

object CsvEngine {

    /**
     * Auto-detects UTF-16 BE (raw Ivy Wallet export), UTF-16 LE, UTF-8 BOM, or plain UTF-8.
     */
    fun decodeBytes(bytes: ByteArray): String {
        if (bytes.size >= 2) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            if (b0 == 0xFE && b1 == 0xFF) {
                return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE)
            }
            if (b0 == 0xFF && b1 == 0xFE) {
                return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE)
            }
        }
        if (bytes.size >= 3) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            val b2 = bytes[2].toInt() and 0xFF
            if (b0 == 0xEF && b1 == 0xBB && b2 == 0xBF) {
                return String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8)
            }
        }
        val sampleLen = minOf(bytes.size, 64)
        var nullCount = 0
        for (i in 0 until sampleLen) if (bytes[i].toInt() == 0) nullCount++
        if (sampleLen >= 8 && nullCount > sampleLen / 4) {
            return String(bytes, Charset.forName("UTF-16"))
        }
        return String(bytes, StandardCharsets.UTF_8)
    }

    /**
     * Auto-detects and parses Transaction CSVs (Ivy Wallet UTF-16, Mizan Clean, YNAB),
     * Budget Plan CSVs (final_17k_budget_plan.csv), and Grocery Plan CSVs (option_a_4week_shopping_trips.csv).
     */
    fun parseAnyCsvBytes(bytes: ByteArray, zoneId: ZoneId = ZoneId.systemDefault()): UniversalCsvResult {
        val text = decodeBytes(bytes)
        val rawLines = text
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .split("\n")
            .filter { it.isNotBlank() }

        if (rawLines.size < 2) {
            return UniversalCsvResult(CsvFileKind.UNKNOWN, "Empty CSV")
        }

        val headers = parseCsvLine(rawLines.first()).map { it.trim().lowercase(Locale.US) }
        val headerSet = headers.toSet()

        if (headerSet.contains("monthly_budget_egp") ||
            (headerSet.contains("pocket") && headerSet.contains("category") && headers.any { it.contains("budget") })
        ) {
            return parseBudgetPlanLines(rawLines, headers)
        }

        if ((headerSet.contains("item") && (headerSet.contains("where") || headerSet.contains("store")) && headers.any { it.contains("price") }) ||
            headerSet.contains("exact_item_sku")
        ) {
            return parseGroceryPlanLines(rawLines, headers)
        }

        val txRes = parseCsvText(text, zoneId)
        return UniversalCsvResult(
            kind = if (txRes.transactions.isNotEmpty()) CsvFileKind.TRANSACTIONS else CsvFileKind.UNKNOWN,
            formatDetected = txRes.formatDetected,
            transactions = txRes.transactions,
            skippedRows = txRes.skippedRows
        )
    }

    private fun parseBudgetPlanLines(rawLines: List<String>, headers: List<String>): UniversalCsvResult {
        val colIndex = headers.withIndex().associate { it.value to it.index }
        fun get(cols: List<String>, vararg names: String): String {
            for (n in names) {
                val idx = colIndex[n]
                if (idx != null && idx < cols.size) {
                    val v = cols[idx].trim()
                    if (v.isNotEmpty()) return v
                }
            }
            return ""
        }

        val categories = mutableListOf<ParsedBudgetCategory>()
        var totalIncome: Double? = null
        var rentAmount: Double? = null
        var savingsGoal: Double? = null
        var skipped = 0

        for (i in 1 until rawLines.size) {
            val cols = parseCsvLine(rawLines[i])
            if (cols.isEmpty() || cols.all { it.isBlank() }) continue

            val pocketRaw = get(cols, "pocket", "pocket_group")
            val catName = get(cols, "category", "name")
            val budgetStr = get(cols, "monthly_budget_egp", "monthly_budget", "budget").replace(",", "")
            val budget = budgetStr.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }
            val rule = get(cols, "rule_and_notes", "notes", "rule")

            if (catName.isBlank() || budget == null) {
                skipped++
                continue
            }

            if (pocketRaw.equals("TOTAL", ignoreCase = true) || catName.equals("ALL CATEGORIES", ignoreCase = true)) {
                totalIncome = budget
                continue
            }

            val pocketLower = pocketRaw.lowercase(Locale.US)
            val pocketGroup = when {
                pocketLower.contains("pocket 1") || pocketLower.contains("pocket_1") || pocketLower.contains("payday") -> PocketGroup.POCKET_1
                pocketLower.contains("pocket 2") || pocketLower.contains("pocket_2") || pocketLower.contains("bank") -> PocketGroup.POCKET_2
                pocketLower.contains("pocket 3") || pocketLower.contains("pocket_3") || pocketLower.contains("weekly") -> PocketGroup.POCKET_3
                else -> PocketGroup.OTHER
            }

            val normalizedCat = normalizeCategoryAlias(catName)
            if (normalizedCat.equals("Rent", ignoreCase = true)) rentAmount = budget
            if (normalizedCat.equals("Savings", ignoreCase = true)) savingsGoal = budget

            categories.add(
                ParsedBudgetCategory(
                    pocketGroup = pocketGroup,
                    categoryName = normalizedCat,
                    monthlyBudget = budget,
                    ruleNote = rule
                )
            )
        }

        if (totalIncome == null && categories.isNotEmpty()) {
            totalIncome = categories.sumOf { it.monthlyBudget }
        }

        return UniversalCsvResult(
            kind = CsvFileKind.BUDGET_PLAN,
            formatDetected = "Mizan Budget Plan CSV",
            budgetPlan = ParsedBudgetPlan(
                monthlyIncome = totalIncome,
                rentAmount = rentAmount,
                savingsGoal = savingsGoal,
                categories = categories
            ),
            skippedRows = skipped
        )
    }

    private fun normalizeCategoryAlias(raw: String): String {
        val low = raw.trim().lowercase(Locale.US)
        return when {
            low.startsWith("rent") -> "Rent"
            low.startsWith("savings") -> "Savings"
            low.startsWith("bills") -> "Bills & Fees"
            low.startsWith("pets") -> "Pets"
            low.startsWith("personal") -> "Personal"
            low.contains("grocer") -> "Groceries"
            low.startsWith("dates") || low.contains("girlfriend") -> "Dates"
            low.contains("solo") -> "Solo Coffee & Takeout"
            low.startsWith("transport") -> "Transport"
            else -> raw.trim()
        }
    }

    private fun parseGroceryPlanLines(rawLines: List<String>, headers: List<String>): UniversalCsvResult {
        val colIndex = headers.withIndex().associate { it.value to it.index }
        fun get(cols: List<String>, vararg names: String): String {
            for (n in names) {
                val idx = colIndex[n]
                if (idx != null && idx < cols.size) {
                    val v = cols[idx].trim()
                    if (v.isNotEmpty()) return v
                }
            }
            return ""
        }

        val items = mutableListOf<ParsedGroceryItem>()
        val seenCoreNames = mutableSetOf<String>()
        var skipped = 0

        for (i in 1 until rawLines.size) {
            val cols = parseCsvLine(rawLines[i])
            if (cols.isEmpty() || cols.all { it.isBlank() }) continue

            val typeRaw = get(cols, "type", "cart_option")
            if (typeRaw.contains("TOTAL", ignoreCase = true)) continue

            val weekRaw = get(cols, "week", "week_number")
            val storeRaw = get(cols, "where", "store", "store_source").ifEmpty { "Carrefour" }
            val nameRaw = get(cols, "item", "exact_item_sku", "name")
            val qtyRaw = get(cols, "quantity", "qty", "monthly_qty").ifEmpty { "1 pack" }
            val priceStr = get(cols, "est_price_egp", "unit_price_egp", "price", "unit_price").replace(",", "")
            val price = priceStr.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }

            if (nameRaw.isBlank() || price == null) {
                skipped++
                continue
            }

            val isCore = typeRaw.contains("core", ignoreCase = true) || weekRaw.equals("0") || weekRaw.contains("every", ignoreCase = true)
            val weekNum = if (isCore) {
                0
            } else {
                Regex("\\d+").find(weekRaw)?.value?.toIntOrNull()?.coerceIn(1, 4) ?: 0
            }

            if (weekNum == 0) {
                val coreKey = "${storeRaw.lowercase(Locale.US)}|${nameRaw.lowercase(Locale.US)}"
                if (!seenCoreNames.add(coreKey)) continue
            }

            items.add(
                ParsedGroceryItem(
                    name = nameRaw,
                    store = storeRaw,
                    weekNumber = weekNum,
                    quantityLabel = qtyRaw,
                    unitPrice = price
                )
            )
        }

        return UniversalCsvResult(
            kind = CsvFileKind.GROCERY_PLAN,
            formatDetected = "Mizan Grocery Plan CSV",
            groceryItems = items,
            skippedRows = skipped
        )
    }

    fun parseCsvBytes(bytes: ByteArray, zoneId: ZoneId = ZoneId.systemDefault()): CsvParseResult {
        val text = decodeBytes(bytes)
        return parseCsvText(text, zoneId)
    }

    fun parseCsvText(text: String, zoneId: ZoneId = ZoneId.systemDefault()): CsvParseResult {
        val rawLines = text
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .split("\n")
            .filter { it.isNotBlank() }

        if (rawLines.size < 2) {
            return CsvParseResult("Empty", emptyList(), 0)
        }

        val headers = parseCsvLine(rawLines.first()).map { it.trim().lowercase(Locale.US) }
        val colIndex = headers.withIndex().associate { it.value to it.index }

        val isIvyRaw = colIndex.containsKey("transfer amount") || colIndex.containsKey("due date") ||
            (colIndex.containsKey("date") && colIndex.containsKey("amount") && colIndex.containsKey("type"))
        val isMizanClean = colIndex.containsKey("amount_egp") || colIndex.containsKey("signed_amount_egp")
        val isYnab = colIndex.containsKey("outflow") && colIndex.containsKey("inflow")

        val format = when {
            isMizanClean -> "Mizan Clean CSV"
            isYnab -> "Budget App (YNAB/Actual) CSV"
            isIvyRaw -> "Ivy Wallet CSV"
            else -> "Generic CSV"
        }

        val parsed = mutableListOf<ParsedCsvTransaction>()
        var skipped = 0

        for (i in 1 until rawLines.size) {
            val cols = parseCsvLine(rawLines[i])
            if (cols.isEmpty() || cols.all { it.isBlank() }) continue

            fun get(vararg names: String): String {
                for (n in names) {
                    val idx = colIndex[n]
                    if (idx != null && idx < cols.size) {
                        val v = cols[idx].trim()
                        if (v.isNotEmpty()) return v
                    }
                }
                return ""
            }

            try {
                val dateStr = get("date")
                val timeStr = get("time")
                if (dateStr.isEmpty()) {
                    skipped++
                    continue
                }
                val ts = parseTimestamp(dateStr, timeStr, zoneId)

                val amount: Double
                val type: String
                if (isYnab) {
                    val out = get("outflow").replace(",", "").toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
                    val inc = get("inflow").replace(",", "").toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
                    if (out > 0.0) {
                        amount = out
                        type = TxType.EXPENSE
                    } else if (inc > 0.0) {
                        amount = inc
                        type = TxType.INCOME
                    } else {
                        skipped++
                        continue
                    }
                } else {
                    val rawAmtStr = get("amount_egp", "amount", "transfer amount").replace(",", "")
                    val rawAmt = rawAmtStr.toDoubleOrNull()?.takeIf { it.isFinite() && it != 0.0 }
                    if (rawAmt == null) {
                        skipped++
                        continue
                    }
                    amount = kotlin.math.abs(rawAmt)
                    val rawType = get("type").uppercase(Locale.US)
                    type = when {
                        rawType.contains("INCOME") -> TxType.INCOME
                        rawType.contains("TRANSFER") -> TxType.TRANSFER
                        rawType.contains("EXPENSE") -> TxType.EXPENSE
                        rawAmt < 0 -> TxType.EXPENSE
                        else -> TxType.EXPENSE
                    }
                }

                val category = get("category").ifEmpty { if (type == TxType.TRANSFER) "Transfer" else "General" }
                val title = get("title", "payee").ifEmpty { "" }
                val account = get("account").ifEmpty { "Bank" }
                val toAccount = get("to account").ifEmpty { null }
                val resolvedType = if (type == TxType.TRANSFER && toAccount == null) TxType.EXPENSE else type
                val note = get("description", "memo", "note")
                val currency = get("currency").ifEmpty { "EGP" }
                val externalId = get("id", "transaction_id").ifEmpty {
                    "csv_${ts}_${amount}_${category.lowercase(Locale.US)}_${account.lowercase(Locale.US)}"
                }

                parsed.add(
                    ParsedCsvTransaction(
                        externalId = externalId,
                        timestampMillis = ts,
                        title = title,
                        categoryName = category,
                        accountName = account,
                        toAccountName = toAccount,
                        amount = amount,
                        type = resolvedType,
                        note = note,
                        currency = currency
                    )
                )
            } catch (_: Exception) {
                skipped++
            }
        }

        return CsvParseResult(format, parsed, skipped)
    }

    fun exportToCleanCsv(
        rows: List<ExportRow>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ByteArray {
        val sb = StringBuilder()
        sb.appendLine("Date,Time,Title,Category,Account,To Account,Amount,Type,Currency,Description,ID")
        val dateFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)
        val timeFmt = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.US)
        for (r in rows) {
            val ldt = LocalDateTime.ofInstant(Instant.ofEpochMilli(r.timestampMillis), zoneId)
            sb.append(escapeCsv(ldt.format(dateFmt))).append(',')
            sb.append(escapeCsv(ldt.format(timeFmt))).append(',')
            sb.append(escapeCsv(r.title)).append(',')
            sb.append(escapeCsv(r.categoryName)).append(',')
            sb.append(escapeCsv(r.accountName)).append(',')
            sb.append(escapeCsv(r.toAccountName ?: "")).append(',')
            sb.append(String.format(Locale.US, "%.2f", r.amount)).append(',')
            sb.append(escapeCsv(r.type)).append(',')
            sb.append(escapeCsv(r.currency)).append(',')
            sb.append(escapeCsv(r.note)).append(',')
            sb.appendLine(escapeCsv(r.externalId ?: r.id.toString()))
        }
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        return bom + sb.toString().toByteArray(StandardCharsets.UTF_8)
    }

    fun exportBudgetPlanCsv(
        monthlyIncome: Double,
        categories: List<ParsedBudgetCategory>
    ): ByteArray {
        val sb = StringBuilder()
        sb.appendLine("Pocket,Category,Monthly_Budget_EGP,Weekly_Allowance_EGP,Rule_And_Notes")
        for (c in categories) {
            val pocketName = when (c.pocketGroup) {
                PocketGroup.POCKET_1 -> "Pocket 1 - Payday Day 1"
                PocketGroup.POCKET_2 -> "Pocket 2 - Bank Reserve"
                PocketGroup.POCKET_3 -> "Pocket 3 - Weekly Card"
                else -> "Other"
            }
            val weekly = if (c.pocketGroup == PocketGroup.POCKET_3) String.format(Locale.US, "%.2f", c.monthlyBudget / 4.0) else ""
            sb.append(escapeCsv(pocketName)).append(',')
            sb.append(escapeCsv(c.categoryName)).append(',')
            sb.append(String.format(Locale.US, "%.2f", c.monthlyBudget)).append(',')
            sb.append(weekly).append(',')
            sb.appendLine(escapeCsv(c.ruleNote))
        }
        sb.appendLine("TOTAL,ALL CATEGORIES,${String.format(Locale.US, "%.2f", monthlyIncome)},,Exported from Mizan")
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        return bom + sb.toString().toByteArray(StandardCharsets.UTF_8)
    }

    data class ExportRow(
        val id: Long,
        val externalId: String?,
        val timestampMillis: Long,
        val title: String,
        val categoryName: String,
        val accountName: String,
        val toAccountName: String?,
        val amount: Double,
        val type: String,
        val currency: String,
        val note: String
    )

    private fun escapeCsv(value: String): String {
        return if (value.contains(',') || value.contains('"') || value.contains('\n')) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }
    }

    private fun parseTimestamp(dateStr: String, timeStr: String, zoneId: ZoneId): Long {
        val clean = dateStr.trim()
        try {
            if (clean.contains("T")) {
                val noZ = clean.removeSuffix("Z")
                val ldt = LocalDateTime.parse(noZ, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                return ldt.atZone(zoneId).toInstant().toEpochMilli()
            }
        } catch (_: Exception) {
        }

        val localDate = try {
            LocalDate.parse(clean.take(10), DateTimeFormatter.ISO_LOCAL_DATE)
        } catch (_: Exception) {
            LocalDate.parse(clean, DateTimeFormatter.ofPattern("MM/dd/yyyy", Locale.US))
        }
        val localTime = if (timeStr.isNotBlank()) {
            try {
                LocalTime.parse(timeStr.trim())
            } catch (_: Exception) {
                LocalTime.NOON
            }
        } else {
            LocalTime.NOON
        }
        return LocalDateTime.of(localDate, localTime).atZone(zoneId).toInstant().toEpochMilli()
    }

    internal fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < line.length && line[i + 1] == '"') {
                        cur.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    cur.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        result.add(cur.toString())
                        cur.setLength(0)
                    }
                    else -> cur.append(ch)
                }
            }
            i++
        }
        result.add(cur.toString())
        return result
    }
}
