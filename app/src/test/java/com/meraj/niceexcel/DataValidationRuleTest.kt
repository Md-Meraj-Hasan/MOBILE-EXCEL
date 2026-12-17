package com.meraj.niceexcel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DataValidationRuleTest {
    @Test fun wholeNumberAcceptsIntegerAndRejectsDecimal() {
        val rule = DataValidationRule("Sheet1", "A1:A10", DataValidationRule.Type.WHOLE)
        assertNull(rule.validateValue("12"))
        assertEquals("Enter a whole number", rule.validateValue("12.5"))
    }

    @Test fun decimalRejectsNonFiniteValues() {
        val rule = DataValidationRule("Sheet1", "A1:A10", DataValidationRule.Type.DECIMAL)
        assertNull(rule.validateValue("1.25"))
        assertEquals("Enter a finite number", rule.validateValue("NaN"))
    }

    @Test fun numericBoundsAreEnforced() {
        val rule = DataValidationRule("Sheet1", "B2:B9", DataValidationRule.Type.DECIMAL, minimum = 1.0, maximum = 5.0)
        assertEquals("Value is below the minimum", rule.validateValue("0.5"))
        assertEquals("Value is above the maximum", rule.validateValue("6"))
        assertNull(rule.validateValue("3"))
    }

    @Test fun listComparisonIsCaseInsensitive() {
        val rule = DataValidationRule("Sheet1", "C1:C5", DataValidationRule.Type.LIST, allowedValues = listOf("Open", "Closed"))
        assertNull(rule.validateValue("open"))
        assertEquals("Choose one of: Open, Closed", rule.validateValue("Other"))
    }

    @Test fun formulasAndBlanksAreAllowed() {
        val rule = DataValidationRule("Sheet1", "A1:A5", DataValidationRule.Type.WHOLE)
        assertNull(rule.validateValue(""))
        assertNull(rule.validateValue("=SUM(B1:B5)"))
    }

    @Test fun invalidRuleDefinitionsAreRejected() {
        assertEquals("Minimum cannot exceed maximum",
            DataValidationRule("Sheet1", "A1:A5", DataValidationRule.Type.DECIMAL, minimum = 10.0, maximum = 1.0).validateDefinition())
        assertEquals("Allowed list cannot be empty",
            DataValidationRule("Sheet1", "A1:A5", DataValidationRule.Type.LIST).validateDefinition())
    }
}
