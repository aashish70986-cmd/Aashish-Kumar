package com.example.data.repository

import com.example.data.database.GameDao
import com.example.data.model.BuildingEntity
import com.example.data.model.GameProfile
import com.example.data.model.LogEntity
import com.example.data.model.QuestEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull

class GameRepository(private val gameDao: GameDao) {

    val profileFlow: Flow<GameProfile?> = gameDao.getProfileFlow()
    val buildingsFlow: Flow<List<BuildingEntity>> = gameDao.getBuildingsFlow()
    val questsFlow: Flow<List<QuestEntity>> = gameDao.getQuestsFlow()
    val logsFlow: Flow<List<LogEntity>> = gameDao.getLogsFlow()

    suspend fun getProfile(): GameProfile? {
        return gameDao.getProfileDirect()
    }

    suspend fun getBuildings(): List<BuildingEntity> {
        return gameDao.getBuildingsDirect()
    }

    suspend fun getQuests(): List<QuestEntity> {
        return gameDao.getQuestsDirect()
    }

    suspend fun updateProfile(profile: GameProfile) {
        gameDao.insertProfile(profile)
    }

    suspend fun updateBuilding(building: BuildingEntity) {
        gameDao.updateBuilding(building)
    }

    suspend fun updateQuest(quest: QuestEntity) {
        gameDao.updateQuest(quest)
    }

    suspend fun insertQuests(quests: List<QuestEntity>) {
        gameDao.insertQuests(quests)
    }

    suspend fun addLog(day: Int, message: String, type: String) {
        gameDao.insertLog(LogEntity(day = day, message = message, type = type))
    }

    suspend fun resetGame() {
        // Clear everything
        gameDao.clearProfile()
        gameDao.clearBuildings()
        gameDao.clearQuests()
        gameDao.clearLogs()

        // Initialize default profile
        val defaultProfile = GameProfile()
        gameDao.insertProfile(defaultProfile)

        // Initialize default buildings
        val defaultBuildings = listOf(
            BuildingEntity(
                type = "HOUSE",
                name = "Cottage",
                count = 2,
                level = 1,
                woodCostBase = 30,
                stoneCostBase = 0,
                goldCostBase = 10,
                description = "Each Cottage increases village housing capacity by 5 villagers."
            ),
            BuildingEntity(
                type = "FARM",
                name = "Wheat Farm",
                count = 1,
                level = 1,
                woodCostBase = 25,
                stoneCostBase = 10,
                goldCostBase = 15,
                description = "Farmers harvest food on the Wheat Farm. Each Farm boosts farmer productivity."
            ),
            BuildingEntity(
                type = "LUMBER_MILL",
                name = "Lumber Mill",
                count = 1,
                level = 1,
                woodCostBase = 25,
                stoneCostBase = 10,
                goldCostBase = 15,
                description = "Lumberjacks chop wood. Each Lumber Mill boosts lumberjack productivity."
            ),
            BuildingEntity(
                type = "QUARRY",
                name = "Stone Quarry",
                count = 0,
                level = 1,
                woodCostBase = 50,
                stoneCostBase = 15,
                goldCostBase = 25,
                description = "Miners extract stone. Each Quarry boosts miner productivity."
            ),
            BuildingEntity(
                type = "BARRACKS",
                name = "Barracks",
                count = 0,
                level = 1,
                woodCostBase = 80,
                stoneCostBase = 40,
                goldCostBase = 50,
                description = "Enables training of Soldiers. Soldiers defend the village from barbarian and bandit raids."
            ),
            BuildingEntity(
                type = "MARKET",
                name = "Marketplace",
                count = 0,
                level = 1,
                woodCostBase = 60,
                stoneCostBase = 30,
                goldCostBase = 40,
                description = "Unlocks the Trade Depot for bartering resources and boosts gold tax collection."
            )
        )
        gameDao.insertBuildings(defaultBuildings)

        // Initialize default quests
        val defaultQuests = listOf(
            QuestEntity(
                id = "QUEST_HOUSE_3",
                title = "Expansion of Shelters",
                description = "Construct 3 Cottages to support more wanderers who seek refuge.",
                targetType = "BUILD_COUNT",
                targetId = "HOUSE",
                targetCount = 3,
                currentCount = 2,
                rewardGold = 50,
                rewardResourceName = "food",
                rewardResourceAmount = 100
            ),
            QuestEntity(
                id = "QUEST_FARM_2",
                title = "Bountiful Fields",
                description = "Construct 2 Wheat Farms to feed your growing population.",
                targetType = "BUILD_COUNT",
                targetId = "FARM",
                targetCount = 2,
                currentCount = 1,
                rewardGold = 60,
                rewardResourceName = "wood",
                rewardResourceAmount = 80
            ),
            QuestEntity(
                id = "QUEST_QUARRY_1",
                title = "Stone Age",
                description = "Build a Stone Quarry to unlock heavy masonry works.",
                targetType = "BUILD_COUNT",
                targetId = "QUARRY",
                targetCount = 1,
                currentCount = 0,
                rewardGold = 100,
                rewardResourceName = "stone",
                rewardResourceAmount = 25
            ),
            QuestEntity(
                id = "QUEST_VILLAGERS_10",
                title = "Hamlet Status",
                description = "Grow your total village population to 10 residents.",
                targetType = "VILLAGER_COUNT",
                targetId = "",
                targetCount = 10,
                currentCount = 5,
                rewardGold = 120,
                rewardResourceName = "wood",
                rewardResourceAmount = 100
            ),
            QuestEntity(
                id = "QUEST_SOLDIERS_2",
                title = "Town Watch",
                description = "Train 2 Soldiers at the Barracks to secure your borders.",
                targetType = "SOLDIER_COUNT",
                targetId = "",
                targetCount = 2,
                currentCount = 0,
                rewardGold = 150,
                rewardResourceName = "gold",
                rewardResourceAmount = 50
            )
        )
        gameDao.insertQuests(defaultQuests)

        // Initial welcome log
        addLog(
            day = 1,
            message = "Welcome, Lord Regent! You have been granted leadership of a small, fledgling hamlet. Construct cottages to house more citizens, farms for nourishment, and barracks for defense. Guard your resources wisely!",
            type = "SUCCESS"
        )
    }

    suspend fun checkAndInitialize() {
        val existingProfile = gameDao.getProfileDirect()
        if (existingProfile == null) {
            resetGame()
        }
    }
}
