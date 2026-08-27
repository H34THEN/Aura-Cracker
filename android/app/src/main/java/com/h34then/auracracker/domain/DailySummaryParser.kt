package com.h34then.auracracker.domain

import com.h34then.auracracker.util.JsonCodec

data class OuraSummary(
    val sleepScore: Int?,
    val activityScore: Int?,
    val readinessScore: Int?,
    val steps: Int?,
)

data class NutritionTotals(
    val energyKcal: Double,
    val proteinG: Double,
    val carbohydrateG: Double,
    val fatG: Double,
)

object DailySummaryParser {
    fun parseOura(summaryJson: String?): OuraSummary? {
        if (summaryJson.isNullOrBlank()) return null
        val root = JsonCodec.mapFromJson(summaryJson)
        @Suppress("UNCHECKED_CAST")
        val oura = root["oura"] as? Map<String, Any?> ?: return null
        return OuraSummary(
            sleepScore = (oura["sleep_score"] as? Number)?.toInt(),
            activityScore = (oura["activity_score"] as? Number)?.toInt(),
            readinessScore = (oura["readiness_score"] as? Number)?.toInt(),
            steps = (oura["steps"] as? Number)?.toInt(),
        )
    }

    fun parseNutritionTotals(summaryJson: String?): NutritionTotals? {
        if (summaryJson.isNullOrBlank()) return null
        val root = JsonCodec.mapFromJson(summaryJson)
        @Suppress("UNCHECKED_CAST")
        val nutrition = root["nutrition"] as? Map<String, Any?> ?: return null
        return NutritionTotals(
            energyKcal = (nutrition["energy_kcal"] as? Number)?.toDouble() ?: 0.0,
            proteinG = (nutrition["protein_g"] as? Number)?.toDouble() ?: 0.0,
            carbohydrateG = (nutrition["carbohydrate_g"] as? Number)?.toDouble() ?: 0.0,
            fatG = (nutrition["fat_g"] as? Number)?.toDouble() ?: 0.0,
        )
    }
}
