package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "game_profile")
data class GameProfile(
    @PrimaryKey val id: Int = 1,
    val day: Int = 1,
    val wood: Int = 100,
    val stone: Int = 20,
    val food: Int = 120,
    val gold: Int = 100,
    val happiness: Int = 100,
    val reputation: Int = 10,
    val villagersCount: Int = 5,
    val farmerCount: Int = 1,
    val lumberjackCount: Int = 1,
    val minerCount: Int = 1,
    val builderCount: Int = 1,
    val soldierCount: Int = 0
) {
    val unassignedCount: Int
        get() = (villagersCount - farmerCount - lumberjackCount - minerCount - builderCount - soldierCount).coerceAtLeast(0)
}

@Entity(tableName = "buildings")
data class BuildingEntity(
    @PrimaryKey val type: String, // HOUSE, FARM, LUMBER_MILL, QUARRY, BARRACKS, MARKET
    val name: String,
    val count: Int = 0,
    val level: Int = 1,
    val woodCostBase: Int,
    val stoneCostBase: Int,
    val goldCostBase: Int,
    val description: String
) {
    val woodCost: Int get() = (woodCostBase * (1.5 * (count + 1))).toInt()
    val stoneCost: Int get() = (stoneCostBase * (1.5 * (count + 1))).toInt()
    val goldCost: Int get() = (goldCostBase * (1.5 * (count + 1))).toInt()
}

@Entity(tableName = "quests")
data class QuestEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val targetType: String, // "BUILD_COUNT", "RESOURCE_COUNT", "VILLAGER_COUNT", "SOLDIER_COUNT"
    val targetId: String,   // HOUSE, wood, etc.
    val targetCount: Int,
    val currentCount: Int = 0,
    val rewardGold: Int,
    val rewardResourceName: String = "", // e.g. "wood", "stone", "food"
    val rewardResourceAmount: Int = 0,
    val isCompleted: Boolean = false,
    val isClaimed: Boolean = false
)

@Entity(tableName = "game_logs")
data class LogEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val day: Int,
    val message: String,
    val type: String // "INFO", "SUCCESS", "WARN", "DANGER"
)
