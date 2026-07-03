package com.example.data.database

import androidx.room.*
import com.example.data.model.BuildingEntity
import com.example.data.model.GameProfile
import com.example.data.model.LogEntity
import com.example.data.model.QuestEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
    // Game Profile
    @Query("SELECT * FROM game_profile WHERE id = 1 LIMIT 1")
    fun getProfileFlow(): Flow<GameProfile?>

    @Query("SELECT * FROM game_profile WHERE id = 1 LIMIT 1")
    suspend fun getProfileDirect(): GameProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: GameProfile)

    // Buildings
    @Query("SELECT * FROM buildings")
    fun getBuildingsFlow(): Flow<List<BuildingEntity>>

    @Query("SELECT * FROM buildings")
    suspend fun getBuildingsDirect(): List<BuildingEntity>

    @Query("SELECT * FROM buildings WHERE type = :type LIMIT 1")
    suspend fun getBuildingByType(type: String): BuildingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBuildings(buildings: List<BuildingEntity>)

    @Update
    suspend fun updateBuilding(building: BuildingEntity)

    // Quests
    @Query("SELECT * FROM quests")
    fun getQuestsFlow(): Flow<List<QuestEntity>>

    @Query("SELECT * FROM quests")
    suspend fun getQuestsDirect(): List<QuestEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuests(quests: List<QuestEntity>)

    @Update
    suspend fun updateQuest(quest: QuestEntity)

    // Logs
    @Query("SELECT * FROM game_logs ORDER BY id DESC")
    fun getLogsFlow(): Flow<List<LogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: LogEntity)

    @Query("DELETE FROM game_logs")
    suspend fun clearLogs()

    @Query("DELETE FROM game_profile")
    suspend fun clearProfile()

    @Query("DELETE FROM buildings")
    suspend fun clearBuildings()

    @Query("DELETE FROM quests")
    suspend fun clearQuests()
}
