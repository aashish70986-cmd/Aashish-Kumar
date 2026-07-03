package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.GameDatabase
import com.example.data.model.BuildingEntity
import com.example.data.model.GameProfile
import com.example.data.model.LogEntity
import com.example.data.model.QuestEntity
import com.example.data.repository.GameRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlin.random.Random

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: GameRepository

    val profileFlow: Flow<GameProfile?>
    val buildingsFlow: Flow<List<BuildingEntity>>
    val questsFlow: Flow<List<QuestEntity>>
    val logsFlow: Flow<List<LogEntity>>

    // Event/Choice Overlay state
    private val _activeEvent = MutableStateFlow<GameEvent?>(null)
    val activeEvent: StateFlow<GameEvent?> = _activeEvent.asStateFlow()

    // Tab Selection State
    private val _selectedTab = MutableStateFlow(0)
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    init {
        val database = GameDatabase.getDatabase(application)
        repository = GameRepository(database.gameDao())

        profileFlow = repository.profileFlow
        buildingsFlow = repository.buildingsFlow
        questsFlow = repository.questsFlow
        logsFlow = repository.logsFlow

        viewModelScope.launch {
            repository.checkAndInitialize()
            refreshQuestsProgress()
        }
    }

    fun selectTab(index: Int) {
        _selectedTab.value = index
    }

    fun dismissEvent() {
        _activeEvent.value = null
    }

    fun resetGame() {
        viewModelScope.launch {
            repository.resetGame()
            _activeEvent.value = null
        }
    }

    // Allocate villagers to jobs
    fun assignJob(jobType: String, delta: Int) {
        viewModelScope.launch {
            val profile = repository.getProfile() ?: return@launch
            
            // Check available idle villagers
            val currentAllocated = profile.farmerCount + profile.lumberjackCount + 
                                   profile.minerCount + profile.builderCount + profile.soldierCount
            val idleCount = profile.villagersCount - currentAllocated

            if (delta > 0 && idleCount <= 0) {
                // No idle villagers to assign
                return@launch
            }

            val newProfile = when (jobType) {
                "FARMER" -> {
                    val newValue = (profile.farmerCount + delta).coerceIn(0, profile.villagersCount)
                    if (delta > 0 && currentAllocated + delta > profile.villagersCount) return@launch
                    profile.copy(farmerCount = newValue)
                }
                "LUMBERJACK" -> {
                    val newValue = (profile.lumberjackCount + delta).coerceIn(0, profile.villagersCount)
                    if (delta > 0 && currentAllocated + delta > profile.villagersCount) return@launch
                    profile.copy(lumberjackCount = newValue)
                }
                "MINER" -> {
                    // Mining requires Quarry built
                    val quarries = repository.getBuildings().find { it.type == "QUARRY" }?.count ?: 0
                    if (quarries == 0 && delta > 0) {
                        repository.addLog(profile.day, "Cannot assign Miner: build a Stone Quarry first!", "WARN")
                        return@launch
                    }
                    val newValue = (profile.minerCount + delta).coerceIn(0, profile.villagersCount)
                    if (delta > 0 && currentAllocated + delta > profile.villagersCount) return@launch
                    profile.copy(minerCount = newValue)
                }
                "BUILDER" -> {
                    val newValue = (profile.builderCount + delta).coerceIn(0, profile.villagersCount)
                    if (delta > 0 && currentAllocated + delta > profile.villagersCount) return@launch
                    profile.copy(builderCount = newValue)
                }
                "SOLDIER" -> {
                    // Soldier requires Barracks built
                    val barracks = repository.getBuildings().find { it.type == "BARRACKS" }?.count ?: 0
                    if (barracks == 0 && delta > 0) {
                        repository.addLog(profile.day, "Cannot assign Soldier: build a Barracks first!", "WARN")
                        return@launch
                    }
                    val newValue = (profile.soldierCount + delta).coerceIn(0, profile.villagersCount)
                    if (delta > 0 && currentAllocated + delta > profile.villagersCount) return@launch
                    profile.copy(soldierCount = newValue)
                }
                else -> profile
            }

            repository.updateProfile(newProfile)
            refreshQuestsProgress()
        }
    }

    // Build building
    fun buildBuilding(type: String) {
        viewModelScope.launch {
            val profile = repository.getProfile() ?: return@launch
            val building = repository.getBuildings().find { it.type == type } ?: return@launch

            val woodCost = building.woodCost
            val stoneCost = building.stoneCost
            val goldCost = building.goldCost

            if (profile.wood < woodCost || profile.stone < stoneCost || profile.gold < goldCost) {
                repository.addLog(profile.day, "Not enough resources to construct ${building.name}!", "WARN")
                return@launch
            }

            // Deduct cost & update buildings
            val updatedProfile = profile.copy(
                wood = profile.wood - woodCost,
                stone = profile.stone - stoneCost,
                gold = profile.gold - goldCost,
                reputation = profile.reputation + 5
            )
            repository.updateProfile(updatedProfile)

            val updatedBuilding = building.copy(count = building.count + 1)
            repository.updateBuilding(updatedBuilding)

            repository.addLog(
                day = profile.day,
                message = "Constructed ${building.name}! Total now: ${updatedBuilding.count}.",
                type = "SUCCESS"
            )

            refreshQuestsProgress()
        }
    }

    // Recruit Migrant
    fun recruitMigrant() {
        viewModelScope.launch {
            val profile = repository.getProfile() ?: return@launch
            val buildings = repository.getBuildings()
            val houses = buildings.find { it.type == "HOUSE" }?.count ?: 0
            val maxCapacity = houses * 5

            if (profile.villagersCount >= maxCapacity) {
                repository.addLog(profile.day, "Cannot recruit migrants: Build more Cottages for housing capacity!", "WARN")
                return@launch
            }

            val foodCost = 40
            val goldCost = 15

            if (profile.food < foodCost || profile.gold < goldCost) {
                repository.addLog(profile.day, "Not enough resources to feed and settle a new migrant!", "WARN")
                return@launch
            }

            val updatedProfile = profile.copy(
                villagersCount = profile.villagersCount + 1,
                food = profile.food - foodCost,
                gold = profile.gold - goldCost,
                happiness = (profile.happiness + 2).coerceAtMost(100)
            )
            repository.updateProfile(updatedProfile)

            repository.addLog(profile.day, "A weary traveler heard of your village's bounty and joined the community as a citizen!", "SUCCESS")
            refreshQuestsProgress()
        }
    }

    // Trade Depot Barter
    fun performTrade(sellResource: String, sellAmount: Int, buyResource: String, buyAmount: Int) {
        viewModelScope.launch {
            val profile = repository.getProfile() ?: return@launch
            
            // Validate marketplace count
            val markets = repository.getBuildings().find { it.type == "MARKET" }?.count ?: 0
            if (markets == 0) {
                repository.addLog(profile.day, "Construct a Marketplace first to enable trading!", "WARN")
                return@launch
            }

            // Check if user has enough resources to sell
            val hasResources = when (sellResource) {
                "wood" -> profile.wood >= sellAmount
                "stone" -> profile.stone >= sellAmount
                "food" -> profile.food >= sellAmount
                "gold" -> profile.gold >= sellAmount
                else -> false
            }

            if (!hasResources) {
                repository.addLog(profile.day, "Cannot trade: insufficient $sellResource stores!", "WARN")
                return@launch
            }

            // Deduct and add
            var woodNew = profile.wood
            var stoneNew = profile.stone
            var foodNew = profile.food
            var goldNew = profile.gold

            when (sellResource) {
                "wood" -> woodNew -= sellAmount
                "stone" -> stoneNew -= sellAmount
                "food" -> foodNew -= sellAmount
                "gold" -> goldNew -= sellAmount
            }

            when (buyResource) {
                "wood" -> woodNew += buyAmount
                "stone" -> stoneNew += buyAmount
                "food" -> foodNew += buyAmount
                "gold" -> goldNew += buyAmount
            }

            val updatedProfile = profile.copy(
                wood = woodNew,
                stone = stoneNew,
                food = foodNew,
                gold = goldNew
            )
            repository.updateProfile(updatedProfile)
            repository.addLog(profile.day, "Traded $sellAmount $sellResource for $buyAmount $buyResource at the Marketplace Trade Depot.", "SUCCESS")
            refreshQuestsProgress()
        }
    }

    // Claim Quest
    fun claimQuest(questId: String) {
        viewModelScope.launch {
            val quests = repository.getQuests()
            val quest = quests.find { it.id == questId } ?: return@launch

            if (!quest.isCompleted || quest.isClaimed) return@launch

            val profile = repository.getProfile() ?: return@launch

            var woodNew = profile.wood
            var stoneNew = profile.stone
            var foodNew = profile.food
            var goldNew = profile.gold + quest.rewardGold

            when (quest.rewardResourceName) {
                "wood" -> woodNew += quest.rewardResourceAmount
                "stone" -> stoneNew += quest.rewardResourceAmount
                "food" -> foodNew += quest.rewardResourceAmount
                "gold" -> goldNew += quest.rewardResourceAmount
            }

            val updatedProfile = profile.copy(
                wood = woodNew,
                stone = stoneNew,
                food = foodNew,
                gold = goldNew,
                reputation = profile.reputation + 10
            )
            repository.updateProfile(updatedProfile)

            val updatedQuest = quest.copy(isClaimed = true)
            repository.updateQuest(updatedQuest)

            repository.addLog(
                day = profile.day,
                message = "Claimed rewards for quest '${quest.title}': +${quest.rewardGold} Gold Crowns and +${quest.rewardResourceAmount} ${quest.rewardResourceName}!",
                type = "SUCCESS"
            )

            refreshQuestsProgress()
        }
    }

    // Advance Day (End Turn)
    fun advanceDay() {
        viewModelScope.launch {
            val profile = repository.getProfile() ?: return@launch
            val buildings = repository.getBuildings()

            val houses = buildings.find { it.type == "HOUSE" }?.count ?: 0
            val farms = buildings.find { it.type == "FARM" }?.count ?: 0
            val mills = buildings.find { it.type == "LUMBER_MILL" }?.count ?: 0
            val quarries = buildings.find { it.type == "QUARRY" }?.count ?: 0
            val barracks = buildings.find { it.type == "BARRACKS" }?.count ?: 0
            val markets = buildings.find { it.type == "MARKET" }?.count ?: 0

            // Production
            val woodProduced = (profile.lumberjackCount * 12 * (1.0 + 0.3 * mills) + profile.builderCount * 2).toInt()
            val foodProduced = (profile.farmerCount * 14 * (1.0 + 0.3 * farms)).toInt()
            
            val stoneProduced = if (quarries > 0) {
                (profile.minerCount * 10 * (1.0 + 0.3 * quarries)).toInt()
            } else {
                (profile.minerCount * 2) // Slow gather without quarries
            }

            val taxBase = profile.villagersCount * 2
            val goldProduced = (taxBase * (1.0 + 0.3 * markets)).toInt()

            // Consumption
            val foodConsumed = profile.villagersCount * 6

            // Apply food changes and calculate happiness
            var newFood = profile.food + foodProduced - foodConsumed
            var newHappiness = profile.happiness
            var newVillagersCount = profile.villagersCount

            var starves = false
            if (newFood < 0) {
                newFood = 0
                newHappiness = (newHappiness - 15).coerceIn(0, 100)
                starves = true
            } else {
                newHappiness = (newHappiness + 3).coerceIn(0, 100)
            }

            // High happiness increases migration / low makes them desert
            if (newHappiness < 30 && Random.nextFloat() < 0.4f && newVillagersCount > 3) {
                newVillagersCount -= 1
                repository.addLog(profile.day, "A miserable villager has abandoned the settlement due to starvation and poor conditions!", "DANGER")
                
                // Adjust job allocations
                adjustAllocationsOnDesertion()
            }

            // Advance values
            var newWood = profile.wood + woodProduced
            var newStone = profile.stone + stoneProduced
            var newGold = profile.gold + goldProduced

            val currentDay = profile.day
            val nextDay = currentDay + 1

            repository.addLog(
                day = currentDay,
                message = "--- END OF DAY $currentDay SUMMARY ---",
                type = "INFO"
            )
            repository.addLog(
                day = currentDay,
                message = "Production: Wood +$woodProduced, Food +$foodProduced, Stone +$stoneProduced, Gold Taxes +$goldProduced.",
                type = "SUCCESS"
            )
            repository.addLog(
                day = currentDay,
                message = "Consumption: Citizens consumed $foodConsumed Food. Stores: Wood $newWood, Food $newFood, Stone $newStone, Gold $newGold.",
                type = if (starves) "DANGER" else "INFO"
            )

            // Trigger Random Events
            var triggerEvent: GameEvent? = null
            if (Random.nextFloat() < 0.45f) {
                triggerEvent = generateRandomEvent(nextDay, newHappiness, profile.soldierCount, barracks)
            }

            // Save intermediate profile state (before event is accepted or processed)
            val intermediateProfile = GameProfile(
                id = 1,
                day = nextDay,
                wood = newWood,
                stone = newStone,
                food = newFood,
                gold = newGold,
                happiness = newHappiness,
                reputation = profile.reputation,
                villagersCount = newVillagersCount,
                farmerCount = profile.farmerCount,
                lumberjackCount = profile.lumberjackCount,
                minerCount = profile.minerCount,
                builderCount = profile.builderCount,
                soldierCount = profile.soldierCount
            )

            repository.updateProfile(intermediateProfile)

            if (triggerEvent != null) {
                _activeEvent.value = triggerEvent
            } else {
                // If no overlay event, log standard morning message
                repository.addLog(nextDay, "Dawn breaks on Day $nextDay. Birds are singing, and the village stirs.", "INFO")
            }

            refreshQuestsProgress()
        }
    }

    private suspend fun adjustAllocationsOnDesertion() {
        val profile = repository.getProfile() ?: return
        // Decrement from heaviest job
        val maxJob = listOf(
            "FARMER" to profile.farmerCount,
            "LUMBERJACK" to profile.lumberjackCount,
            "MINER" to profile.minerCount,
            "BUILDER" to profile.builderCount,
            "SOLDIER" to profile.soldierCount
        ).maxByOrNull { it.second }

        if (maxJob != null && maxJob.second > 0) {
            val updated = when (maxJob.first) {
                "FARMER" -> profile.copy(farmerCount = (profile.farmerCount - 1).coerceAtLeast(0))
                "LUMBERJACK" -> profile.copy(lumberjackCount = (profile.lumberjackCount - 1).coerceAtLeast(0))
                "MINER" -> profile.copy(minerCount = (profile.minerCount - 1).coerceAtLeast(0))
                "BUILDER" -> profile.copy(builderCount = (profile.builderCount - 1).coerceAtLeast(0))
                "SOLDIER" -> profile.copy(soldierCount = (profile.soldierCount - 1).coerceAtLeast(0))
                else -> profile
            }
            repository.updateProfile(updated)
        }
    }

    // Handles interactive choice resolution
    fun resolveEventChoice(optionIndex: Int) {
        viewModelScope.launch {
            val currentEvent = _activeEvent.value ?: return@launch
            val profile = repository.getProfile() ?: return@launch
            val selectedOption = currentEvent.options.getOrNull(optionIndex) ?: return@launch

            // Apply modifications
            var wood = profile.wood
            var stone = profile.stone
            var food = profile.food
            var gold = profile.gold
            var happiness = profile.happiness
            var reputation = profile.reputation
            var soldiers = profile.soldierCount
            var villagers = profile.villagersCount

            // Cost Check
            if (selectedOption.costWood > wood || selectedOption.costStone > stone || 
                selectedOption.costFood > food || selectedOption.costGold > gold) {
                repository.addLog(profile.day, "Cannot select this choice: insufficient resources!", "WARN")
                return@launch
            }

            // Deduct costs
            wood -= selectedOption.costWood
            stone -= selectedOption.costStone
            food -= selectedOption.costFood
            gold -= selectedOption.costGold

            // Apply rewards/penalties
            wood += selectedOption.rewardWood
            stone += selectedOption.rewardStone
            food += selectedOption.rewardFood
            gold += selectedOption.rewardGold
            happiness = (happiness + selectedOption.rewardHappiness).coerceIn(0, 100)
            reputation = (reputation + selectedOption.rewardReputation).coerceAtLeast(0)
            villagers = (villagers + selectedOption.rewardVillagers).coerceAtLeast(3)

            val nextProfile = profile.copy(
                wood = wood,
                stone = stone,
                food = food,
                gold = gold,
                happiness = happiness,
                reputation = reputation,
                villagersCount = villagers
            )

            repository.updateProfile(nextProfile)
            repository.addLog(profile.day, "${selectedOption.logMessage}", "SUCCESS")

            _activeEvent.value = null
            refreshQuestsProgress()
        }
    }

    private suspend fun generateRandomEvent(day: Int, happiness: Int, soldierCount: Int, barracksCount: Int): GameEvent {
        val rand = Random.nextInt(5)
        return when (rand) {
            0 -> {
                // Bandit Raid
                val banditStrength = (day * 1.5 + 8).toInt()
                val defenseStrength = soldierCount * 12 + barracksCount * 10
                val win = defenseStrength >= banditStrength

                if (win) {
                    GameEvent(
                        title = "Bandit Attack!",
                        description = "A pack of highwaymen from the neighboring forest has marched upon our village gates demanding gold! Luckily, our armed guard stands ready to meet them. Bandit Strength: $banditStrength, Defense Strength: $defenseStrength.",
                        imageResourceName = "ic_shield",
                        options = listOf(
                            EventOption(
                                text = "Engage combat and protect our villagers!",
                                logMessage = "Our military defense defeated the raiders! We captured some bandit equipment (+20 Gold Crowns, +5 Reputation).",
                                rewardGold = 20,
                                rewardReputation = 5
                            )
                        )
                    )
                } else {
                    GameEvent(
                        title = "Bandit Attack!",
                        description = "A band of brigands has stormed the village! We do not have enough soldiers or fortifications to repel them. Bandit Strength: $banditStrength, Defense Strength: $defenseStrength.",
                        imageResourceName = "ic_shield",
                        options = listOf(
                            EventOption(
                                text = "Surrender some stock to placate them (Pay 30 Wood, 30 Food)",
                                logMessage = "We paid off the brigands to save lives. Morale was hit hard (-10 Happiness).",
                                costWood = 30,
                                costFood = 30,
                                rewardHappiness = -10
                            ),
                            EventOption(
                                text = "Stand and fight anyway (Risky!)",
                                logMessage = "The brigands ransacked the settlement! They stole 40 Gold and injured citizens (-15 Happiness, -5 Reputation).",
                                rewardGold = -40,
                                rewardHappiness = -15,
                                rewardReputation = -5
                            )
                        )
                    )
                }
            }
            1 -> {
                // Wandering Merchant
                GameEvent(
                    title = "Wandering Merchant",
                    description = "Albrecht, a traveling spice and tapestry seller, arrives at the market with a mule-cart of exotic wares. He is offering unique trades.",
                    imageResourceName = "ic_store",
                    options = listOf(
                        EventOption(
                            text = "Buy 50 Food for 30 Gold Crowns",
                            logMessage = "Bought food rations from the traveler to secure our food safety.",
                            costGold = 30,
                            rewardFood = 50
                        ),
                        EventOption(
                            text = "Sell 50 Wood for 40 Gold Crowns",
                            logMessage = "Sold excess timber logs for hard currency.",
                            costWood = 50,
                            rewardGold = 40
                        ),
                        EventOption(
                            text = "Politely bid him safe travels",
                            logMessage = "Declined the trades. Albrecht left for the next castle.",
                            rewardReputation = 2
                        )
                    )
                )
            }
            2 -> {
                // Wandering Priest
                GameEvent(
                    title = "A Saintly Pilgrim",
                    description = "A devout pilgrim from the grand southern cathedrals visits our village. He offers to bless our fields and citizens in exchange for charity.",
                    imageResourceName = "ic_church",
                    options = listOf(
                        EventOption(
                            text = "Donate 25 Gold Crowns to the church",
                            logMessage = "The pilgrim blessed our cottages and blessed our citizens. Village morale skyrocketed! (+20 Happiness, +10 Reputation).",
                            costGold = 25,
                            rewardHappiness = 20,
                            rewardReputation = 10
                        ),
                        EventOption(
                            text = "Decline and request his prayers for free",
                            logMessage = "The priest smiled warmly and shared a sermon. Happiness increased slightly (+5 Happiness).",
                            rewardHappiness = 5
                        )
                    )
                )
            }
            3 -> {
                // Rogue Fire
                GameEvent(
                    title = "Timber Yard Fire!",
                    description = "A stray spark from a hearth has set a section of the lumber stacks ablaze! We need immediate actions to contain the fire.",
                    imageResourceName = "ic_fire",
                    options = listOf(
                        EventOption(
                            text = "Order citizens to smother the flames (Lose 40 Wood)",
                            logMessage = "We smothered the fire but lost a substantial pile of seasoned timber.",
                            rewardWood = -40,
                            rewardHappiness = -3
                        ),
                        EventOption(
                            text = "Pay builders 20 Gold Crowns to safely dismantle the area",
                            logMessage = "Builders contained the spark professionally. No wood was damaged.",
                            costGold = 20,
                            rewardHappiness = 5
                        )
                    )
                )
            }
            else -> {
                // Traveling Minstrels
                GameEvent(
                    title = "Traveling Troubadours",
                    description = "A group of merry lutenists and jugglers enter the village tavern. They offer to host an grand feast if we supply some food.",
                    imageResourceName = "ic_music",
                    options = listOf(
                        EventOption(
                            text = "Provide 40 Food for a village feast!",
                            logMessage = "The tavern feast was legendary! Villagers sang and danced into the night (+15 Happiness, +5 Reputation).",
                            costFood = 40,
                            rewardHappiness = 15,
                            rewardReputation = 5
                        ),
                        EventOption(
                            text = "Turn them away to save rations",
                            logMessage = "The minstrels left disappointed. Villagers grumbled about the lack of entertainment (-5 Happiness).",
                            rewardHappiness = -5
                        )
                    )
                )
            }
        }
    }

    private suspend fun refreshQuestsProgress() {
        val profile = repository.getProfile() ?: return
        val buildings = repository.getBuildings()
        val quests = repository.getQuests()

        val houses = buildings.find { it.type == "HOUSE" }?.count ?: 0
        val farms = buildings.find { it.type == "FARM" }?.count ?: 0
        val quarries = buildings.find { it.type == "QUARRY" }?.count ?: 0

        val updatedQuests = quests.map { quest ->
            if (quest.isClaimed) return@map quest

            val currentCount = when (quest.targetType) {
                "BUILD_COUNT" -> {
                    when (quest.targetId) {
                        "HOUSE" -> houses
                        "FARM" -> farms
                        "QUARRY" -> quarries
                        else -> 0
                    }
                }
                "RESOURCE_COUNT" -> {
                    when (quest.targetId) {
                        "wood" -> profile.wood
                        "stone" -> profile.stone
                        "food" -> profile.food
                        "gold" -> profile.gold
                        else -> 0
                    }
                }
                "VILLAGER_COUNT" -> profile.villagersCount
                "SOLDIER_COUNT" -> profile.soldierCount
                else -> 0
            }

            val isCompleted = currentCount >= quest.targetCount
            quest.copy(currentCount = currentCount, isCompleted = isCompleted)
        }

        repository.insertQuests(updatedQuests)
    }
}

data class GameEvent(
    val title: String,
    val description: String,
    val imageResourceName: String,
    val options: List<EventOption>
)

data class EventOption(
    val text: String,
    val logMessage: String,
    val costWood: Int = 0,
    val costStone: Int = 0,
    val costFood: Int = 0,
    val costGold: Int = 0,
    val rewardWood: Int = 0,
    val rewardStone: Int = 0,
    val rewardFood: Int = 0,
    val rewardGold: Int = 0,
    val rewardHappiness: Int = 0,
    val rewardReputation: Int = 0,
    val rewardVillagers: Int = 0
)
