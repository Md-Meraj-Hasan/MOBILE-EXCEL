package com.meraj.niceexcel

/**
 * A workbook-level validation rule scoped to a worksheet and a bounded A1 range.
 */
internal data class DataValidationRule(
    val sheet: String,
    val range: String,
    val type: Type,
    val allowedValues: List<String> = emptyList(),
    val minimum: Double? = null,
    val maximum: Double? = null
) {
    enum class Type { WHOLE, DECIMAL, TEXT, LIST }

    fun validateDefinition(): String? {
        if (sheet.isBlank()) return "Worksheet name is required"
        if (!Regex("^[A-Z]{1,3}[1-9][0-9]*:[A-Z]{1,3}[1-9][0-9]*$").matches(range.uppercase())) {
            return "Range must be a bounded A1 range"
        }
        if (minimum != null && maximum != null && minimum > maximum) {
            return "Minimum cannot exceed maximum"
        }
        if (type == Type.LIST && allowedValues.isEmpty()) return "Allowed list cannot be empty"
        if (type != Type.LIST && allowedValues.isNotEmpty()) return "Allowed values apply only to list rules"
        return null
    }

    /** Null means valid; otherwise returns a user-facing validation error. */
    fun validateValue(rawValue: String): String? {
        if (rawValue.isBlank() || rawValue.trimStart().startsWith("=")) return null
        return when (type) {
            Type.WHOLE -> {
                val number = rawValue.trim().toLongOrNull() ?: return "Enter a whole number"
                if (minimum != null && number.toDouble() < minimum) return "Value is below the minimum"
                if (maximum != null && number.toDouble() > maximum) return "Value is above the maximum"
                null
            }
            Type.DECIMAL -> {
                val number = rawValue.trim().toDoubleOrNull() ?: return "Enter a decimal number"
                if (!number.isFinite()) return "Enter a finite number"
                if (minimum != null && number < minimum) return "Value is below the minimum"
                if (maximum != null && number > maximum) return "Value is above the maximum"
                null
            }
            Type.TEXT -> if (rawValue.toDoubleOrNull() != null) "Enter text, not a number" else null
            Type.LIST -> if (allowedValues.any { it.equals(rawValue, ignoreCase = true) }) null
                else "Choose one of: ${allowedValues.joinToString(", ")}"
        }
    }
}
