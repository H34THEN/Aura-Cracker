package com.h34then.auracracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TodaySummaryParseTest {
    @Test
    fun parseOura_extractsScores() {
        val json = """
            {
              "date": "2026-08-27",
              "oura": {
                "sleep_score": 82,
                "activity_score": 75,
                "readiness_score": 88,
                "steps": 8000
              }
            }
        """.trimIndent()
        val oura = DailySummaryParser.parseOura(json)
        requireNotNull(oura)
        assertEquals(82, oura.sleepScore)
        assertEquals(75, oura.activityScore)
        assertEquals(88, oura.readinessScore)
        assertEquals(8000, oura.steps)
    }

    @Test
    fun parseOura_nullWhenMissing() {
        assertNull(DailySummaryParser.parseOura("""{"date":"2026-08-27"}"""))
        assertNull(DailySummaryParser.parseOura(null))
    }

    @Test
    fun parseNutritionTotals_sumsFields() {
        val json = """
            {
              "nutrition": {
                "energy_kcal": 2100.5,
                "protein_g": 120.0,
                "carbohydrate_g": 200.0,
                "fat_g": 70.0
              }
            }
        """.trimIndent()
        val totals = DailySummaryParser.parseNutritionTotals(json)
        requireNotNull(totals)
        assertEquals(2100.5, totals.energyKcal, 0.01)
        assertEquals(120.0, totals.proteinG, 0.01)
    }
}
