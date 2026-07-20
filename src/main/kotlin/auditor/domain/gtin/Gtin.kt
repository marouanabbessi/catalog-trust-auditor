package auditor.domain.gtin

object Gtin {
    private val lengths = setOf(8, 12, 13, 14)

    fun check(raw: String?): GtinCheck {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) {
            return GtinCheck(valid = false, rule = "GTIN_MISSING", message = "GTIN is missing")
        }
        if (!value.all { it in '0'..'9' }) {
            return GtinCheck(valid = false, rule = "GTIN_FORMAT", message = "GTIN must contain digits only")
        }
        if (value.length !in lengths) {
            return GtinCheck(
                valid = false,
                rule = "GTIN_LENGTH",
                message = "GTIN must have 8, 12, 13 or 14 digits; got ${value.length}",
            )
        }
        val expected = checkDigit(value.dropLast(1))
        val actual = value.last().digitToInt()
        if (expected != actual) {
            return GtinCheck(
                valid = false,
                rule = "GTIN_CHECK_DIGIT",
                message = "Expected check digit $expected, got $actual",
                length = value.length,
                checkDigit = actual,
            )
        }
        return GtinCheck(
            valid = true,
            message = "Valid GTIN-${value.length}",
            length = value.length,
            checkDigit = actual,
        )
    }

    fun checkDigit(body: String): Int {
        require(body.isNotEmpty() && body.all { it in '0'..'9' }) { "GTIN body must be digits only" }
        val digits = body.map { it.digitToInt() }
        val sum = digits.mapIndexed { index, digit ->
            val weight = if ((digits.size - 1 - index) % 2 == 0) 3 else 1
            digit * weight
        }.sum()
        return (10 - (sum % 10)) % 10
    }

    fun isReserved(gtin: String): Boolean =
        gtin.startsWith("02") || gtin.startsWith("04") || gtin.startsWith("2")

    fun isCoupon(gtin: String): Boolean =
        gtin.startsWith("05") || gtin.startsWith("98") || gtin.startsWith("99")
}
