package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.BuildingEntity
import com.example.data.model.GameProfile
import com.example.data.model.LogEntity
import com.example.data.model.QuestEntity
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.GameViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    VillageGameApp(
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

@Composable
fun VillageGameApp(
    modifier: Modifier = Modifier,
    viewModel: GameViewModel = viewModel()
) {
    val profileState by viewModel.profileFlow.collectAsStateWithLifecycle(initialValue = null)
    val buildingsState by viewModel.buildingsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val questsState by viewModel.questsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val logsState by viewModel.logsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val activeEvent by viewModel.activeEvent.collectAsStateWithLifecycle()

    val profile = profileState

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (profile == null) {
            // Loading State
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                // 1. HUD Banner (Status & Stats)
                VillageHud(profile = profile, buildings = buildingsState)

                // 2. Resource Counts Panel
                ResourceBar(profile = profile)

                // 3. Tab Specific Panel (Flexible Space)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    when (selectedTab) {
                        0 -> VillageOverviewScreen(
                            profile = profile,
                            buildings = buildingsState,
                            viewModel = viewModel
                        )
                        1 -> ConstructionScreen(
                            buildings = buildingsState,
                            profile = profile,
                            viewModel = viewModel
                        )
                        2 -> CitizenAllocationScreen(
                            profile = profile,
                            buildings = buildingsState,
                            viewModel = viewModel
                        )
                        3 -> RealmQuestsScreen(
                            quests = questsState,
                            viewModel = viewModel
                        )
                        4 -> ChroniclesScreen(
                            logs = logsState,
                            viewModel = viewModel
                        )
                    }
                }

                // 4. Bottom Tab Bar
                VillageBottomNavigation(
                    selectedTab = selectedTab,
                    onTabSelected = { viewModel.selectTab(it) }
                )
            }

            // Interactive Event Pop-up Overlay
            activeEvent?.let { event ->
                Dialog(onDismissRequest = { /* Force action, no dismiss outside */ }) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp)),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                val icon = when (event.imageResourceName) {
                                    "ic_shield" -> Icons.Default.Shield
                                    "ic_store" -> Icons.Default.Store
                                    "ic_church" -> Icons.Default.Church
                                    "ic_fire" -> Icons.Default.LocalFireDepartment
                                    else -> Icons.Default.Campaign
                                }
                                Icon(
                                    imageVector = icon,
                                    contentDescription = "Event Category",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = event.title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = event.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                lineHeight = 20.sp
                            )

                            Spacer(modifier = Modifier.height(20.dp))

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                event.options.forEachIndexed { idx, option ->
                                    val isAffordable = profile.wood >= option.costWood &&
                                            profile.stone >= option.costStone &&
                                            profile.food >= option.costFood &&
                                            profile.gold >= option.costGold

                                    Button(
                                        onClick = { viewModel.resolveEventChoice(idx) },
                                        enabled = isAffordable,
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isAffordable) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceVariant
                                        ),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = option.text,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (isAffordable) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center
                                            )
                                            // Cost Badge if any
                                            if (option.costWood > 0 || option.costStone > 0 || option.costFood > 0 || option.costGold > 0) {
                                                Spacer(modifier = Modifier.height(2.dp))
                                                val costText = mutableListOf<String>()
                                                if (option.costWood > 0) costText.add("${option.costWood} Wood")
                                                if (option.costStone > 0) costText.add("${option.costStone} Stone")
                                                if (option.costFood > 0) costText.add("${option.costFood} Food")
                                                if (option.costGold > 0) costText.add("${option.costGold} Gold")
                                                Text(
                                                    text = "Cost: " + costText.joinToString(", "),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.error,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// 1. HUD Banner
@Composable
fun VillageHud(profile: GameProfile, buildings: List<BuildingEntity>) {
    val houses = buildings.find { it.type == "HOUSE" }?.count ?: 0
    val maxCapacity = houses * 5

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Day Badge
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CalendarToday,
                        contentDescription = "Day",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Day ${profile.day}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // Reputation Badge
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = "Reputation",
                        tint = Color(0xFFFFD700), // Pure Gold
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Rep: ${profile.reputation}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Happiness Badge
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val hapColor = when {
                        profile.happiness >= 70 -> Color(0xFF4CAF50) // Green
                        profile.happiness >= 40 -> Color(0xFFFFEB3B) // Yellow
                        else -> Color(0xFFF44336) // Red
                    }
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = "Happiness",
                        tint = hapColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${profile.happiness}%",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = hapColor
                    )
                }

                // Housing Capacity
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = "Housing",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${profile.villagersCount}/$maxCapacity",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// 2. Resource Counts Panel
@Composable
fun ResourceBar(profile: GameProfile) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
            .padding(vertical = 8.dp, horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        ResourceItem(
            name = "Wood",
            amount = profile.wood,
            icon = Icons.Default.Terrain,
            color = Color(0xFF8B5A2B) // Lumber brown
        )
        ResourceItem(
            name = "Stone",
            amount = profile.stone,
            icon = Icons.Default.Landscape,
            color = Color(0xFF808080) // Grey
        )
        ResourceItem(
            name = "Food",
            amount = profile.food,
            icon = Icons.Default.Grass,
            color = Color(0xFF2E7D32) // Harvest green
        )
        ResourceItem(
            name = "Gold",
            amount = profile.gold,
            icon = Icons.Default.MonetizationOn,
            color = Color(0xFFFFB300) // Shiny gold
        )
    }
}

@Composable
fun RowScope.ResourceItem(name: String, amount: Int, icon: ImageVector, color: Color) {
    Card(
        modifier = Modifier
            .weight(1f)
            .padding(horizontal = 4.dp),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = name,
                tint = color,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "$amount",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// 3. Tab Specific Screens

// TAB 0: OVERVIEW
@Composable
fun VillageOverviewScreen(
    profile: GameProfile,
    buildings: List<BuildingEntity>,
    viewModel: GameViewModel
) {
    val houses = buildings.find { it.type == "HOUSE" }?.count ?: 0
    val maxCapacity = houses * 5

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Hero Image Frame with beautiful medieval banner art
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_medieval_village_hero),
                contentDescription = "My Medieval Village",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            // Vignette gradient
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f))
                        )
                    )
            )
            // Overlay text
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.Bottom
            ) {
                Text(
                    text = "Lordswood Hamlet",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "A quiet settlement of the eastern borderland.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Village Quick Stats Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = "Settlement Status",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Population:", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Active Houses:", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Idle Citizens:", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${profile.villagersCount} citizens", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Text("$houses Cottage(s) (Cap: $maxCapacity)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Text("${profile.unassignedCount} idle", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = if (profile.unassignedCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Quick Actions Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Recruit Migrant Button
            val isHousingAvailable = profile.villagersCount < maxCapacity
            val hasRecruitCost = profile.food >= 40 && profile.gold >= 15
            Button(
                onClick = { viewModel.recruitMigrant() },
                enabled = isHousingAvailable && hasRecruitCost,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .testTag("recruit_villager_button"),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.PersonAdd, contentDescription = "Recruit")
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.Start) {
                        Text("Settle Migrant", style = MaterialTheme.typography.labelLarge)
                        Text("Cost: 40 Food, 15 Gold", style = MaterialTheme.typography.bodySmall, fontSize = 9.sp)
                    }
                }
            }

            // Next Day Button
            Button(
                onClick = { viewModel.advanceDay() },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .weight(1.1f)
                    .height(56.dp)
                    .testTag("next_day_button"),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Next Day")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("End Day / Next Day", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// TAB 1: CONSTRUCTION
@Composable
fun ConstructionScreen(
    buildings: List<BuildingEntity>,
    profile: GameProfile,
    viewModel: GameViewModel
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "Construct Guild Halls & Cots",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }

        items(buildings) { building ->
            val isAffordable = profile.wood >= building.woodCost &&
                    profile.stone >= building.stoneCost &&
                    profile.gold >= building.goldCost

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("building_card_${building.type.lowercase()}"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left Building Icon
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        val icon = when (building.type) {
                            "HOUSE" -> Icons.Default.Home
                            "FARM" -> Icons.Default.Grass
                            "LUMBER_MILL" -> Icons.Default.Handyman
                            "QUARRY" -> Icons.Default.Construction
                            "BARRACKS" -> Icons.Default.Shield
                            "MARKET" -> Icons.Default.Store
                            else -> Icons.Default.Build
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = building.name,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    // Center Details
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = building.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Badge(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ) {
                                Text("Qty: ${building.count}")
                            }
                        }
                        Text(
                            text = building.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 14.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        
                        // Costs Row
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CostBadge("Wood", building.woodCost, profile.wood >= building.woodCost)
                            CostBadge("Stone", building.stoneCost, profile.stone >= building.stoneCost)
                            CostBadge("Gold", building.goldCost, profile.gold >= building.goldCost)
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Right Build Button
                    Button(
                        onClick = { viewModel.buildBuilding(building.type) },
                        enabled = isAffordable,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("build_button_${building.type.lowercase()}")
                    ) {
                        Text(
                            text = "Build",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CostBadge(label: String, cost: Int, hasEnough: Boolean) {
    if (cost == 0) return
    val tintColor = if (hasEnough) Color(0xFF4CAF50) else Color(0xFFF44336)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(tintColor)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = "$cost $label",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = tintColor.copy(alpha = 0.9f),
            fontSize = 10.sp
        )
    }
}

// TAB 2: CITIZEN ALLOCATION
@Composable
fun CitizenAllocationScreen(
    profile: GameProfile,
    buildings: List<BuildingEntity>,
    viewModel: GameViewModel
) {
    val totalWorkersAllocated = profile.farmerCount + profile.lumberjackCount +
            profile.minerCount + profile.builderCount + profile.soldierCount
    val idleCount = (profile.villagersCount - totalWorkersAllocated).coerceAtLeast(0)

    val quarries = buildings.find { it.type == "QUARRY" }?.count ?: 0
    val barracks = buildings.find { it.type == "BARRACKS" }?.count ?: 0
    val markets = buildings.find { it.type == "MARKET" }?.count ?: 0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)),
                shape = RoundedCornerShape(10.dp),
                border = borderStroke()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Workforce Command",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Assign jobs to keep production flowing",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "$idleCount IDLE",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Job 1: Farmers
        item {
            JobAllocationCard(
                title = "Farmer",
                count = profile.farmerCount,
                description = "Gathers Food each turn. Essential to prevent starvation and desertion.",
                icon = Icons.Default.Grass,
                onPlus = { viewModel.assignJob("FARMER", 1) },
                onMinus = { viewModel.assignJob("FARMER", -1) },
                plusTag = "job_farmer_plus",
                minusTag = "job_farmer_minus"
            )
        }

        // Job 2: Lumberjacks
        item {
            JobAllocationCard(
                title = "Lumberjack",
                count = profile.lumberjackCount,
                description = "Chops Wood each turn. Crucial for constructing buildings.",
                icon = Icons.Default.Forest,
                onPlus = { viewModel.assignJob("LUMBERJACK", 1) },
                onMinus = { viewModel.assignJob("LUMBERJACK", -1) },
                plusTag = "job_lumberjack_plus",
                minusTag = "job_lumberjack_minus"
            )
        }

        // Job 3: Miners
        item {
            val hasQuarry = quarries > 0
            JobAllocationCard(
                title = "Miner",
                count = profile.minerCount,
                description = "Extracts Stone. Highly effective with an active Stone Quarry.",
                icon = Icons.Default.Landscape,
                onPlus = { viewModel.assignJob("MINER", 1) },
                onMinus = { viewModel.assignJob("MINER", -1) },
                locked = !hasQuarry,
                lockReason = "Build a Stone Quarry first",
                plusTag = "job_miner_plus",
                minusTag = "job_miner_minus"
            )
        }

        // Job 4: Builders
        item {
            JobAllocationCard(
                title = "Builder",
                count = profile.builderCount,
                description = "Dismantles hazards and helps gather a small trickling of Wood/Stone.",
                icon = Icons.Default.Construction,
                onPlus = { viewModel.assignJob("BUILDER", 1) },
                onMinus = { viewModel.assignJob("BUILDER", -1) },
                plusTag = "job_builder_plus",
                minusTag = "job_builder_minus"
            )
        }

        // Job 5: Soldiers
        item {
            val hasBarracks = barracks > 0
            JobAllocationCard(
                title = "Soldier",
                count = profile.soldierCount,
                description = "Defends your stores from bandit raids and wild beasts.",
                icon = Icons.Default.Shield,
                onPlus = { viewModel.assignJob("SOLDIER", 1) },
                onMinus = { viewModel.assignJob("SOLDIER", -1) },
                locked = !hasBarracks,
                lockReason = "Build a Barracks first",
                plusTag = "job_soldier_plus",
                minusTag = "job_soldier_minus"
            )
        }

        // Trade Barter section (Marketplace exclusive!)
        if (markets > 0) {
            item {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Marketplace Trade Depot",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Resource Barter",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TradeButton("Wood -> Gold", onClick = { viewModel.performTrade("wood", 30, "gold", 15) }, enabled = profile.wood >= 30)
                            TradeButton("Gold -> Stone", onClick = { viewModel.performTrade("gold", 25, "stone", 10) }, enabled = profile.gold >= 25)
                            TradeButton("Gold -> Food", onClick = { viewModel.performTrade("gold", 20, "food", 30) }, enabled = profile.gold >= 20)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TradeButton(label: String, onClick: () -> Unit, enabled: Boolean) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        modifier = Modifier.height(42.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun JobAllocationCard(
    title: String,
    count: Int,
    description: String,
    icon: ImageVector,
    onPlus: () -> Unit,
    onMinus: () -> Unit,
    locked: Boolean = false,
    lockReason: String = "",
    plusTag: String = "",
    minusTag: String = ""
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (locked) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceVariant
        ),
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icon frame
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (locked) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (locked) Icons.Default.Lock else icon,
                    contentDescription = title,
                    tint = if (locked) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f) else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Details
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (locked) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (locked) "Locked: $lockReason" else description,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (locked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    lineHeight = 14.sp
                )
            }

            if (!locked) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Minus Button
                    IconButton(
                        onClick = onMinus,
                        modifier = Modifier
                            .size(36.dp)
                            .background(MaterialTheme.colorScheme.surface, CircleShape)
                            .testTag(minusTag)
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Decrease", tint = MaterialTheme.colorScheme.primary)
                    }

                    // Count
                    Text(
                        text = "$count",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Plus Button
                    IconButton(
                        onClick = onPlus,
                        modifier = Modifier
                            .size(36.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                            .testTag(plusTag)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Increase", tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
        }
    }
}

// TAB 3: REALM QUESTS
@Composable
fun RealmQuestsScreen(
    quests: List<QuestEntity>,
    viewModel: GameViewModel
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "Royal Quests & Decrees",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }

        if (quests.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No quests issued by the realm.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                }
            }
        } else {
            items(quests) { quest ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = quest.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = quest.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 16.sp
                                )
                            }
                            
                            Spacer(modifier = Modifier.width(8.dp))

                            // Claim / Completed Badge
                            if (quest.isClaimed) {
                                Badge(
                                    containerColor = Color(0xFF4CAF50),
                                    contentColor = Color.White
                                ) {
                                    Text("Claimed")
                                }
                            } else if (quest.isCompleted) {
                                Button(
                                    onClick = { viewModel.claimQuest(quest.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD700)),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "Claim",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.Black
                                    )
                                }
                            } else {
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f),
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ) {
                                    Text("Active")
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Progress Row
                        val progress = if (quest.targetCount > 0) {
                            (quest.currentCount.toFloat() / quest.targetCount.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(6.dp)
                                    .clip(CircleShape),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "${quest.currentCount}/${quest.targetCount}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Rewards Info
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CardGiftcard,
                                contentDescription = "Reward",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Rewards: ${quest.rewardGold} Gold Crowns" + 
                                        if (quest.rewardResourceAmount > 0) ", ${quest.rewardResourceAmount} ${quest.rewardResourceName.replaceFirstChar { it.uppercase() }}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }
    }
}

// TAB 4: CHRONICLES (LOGS)
@Composable
fun ChroniclesScreen(
    logs: List<LogEntity>,
    viewModel: GameViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Chronicles of Lordswood",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            TextButton(
                onClick = { viewModel.resetGame() },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Reset Game", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Reset Empire", style = MaterialTheme.typography.labelMedium)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (logs.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "A brand new scroll has been unrolled. No history recorded yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(logs) { log ->
                    val colorAccent = when (log.type) {
                        "SUCCESS" -> Color(0xFF4CAF50)
                        "WARN" -> Color(0xFFFF9800)
                        "DANGER" -> Color(0xFFF44336)
                        else -> MaterialTheme.colorScheme.primary
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            // Left Day indicator
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(colorAccent.copy(alpha = 0.12f))
                                    .border(1.dp, colorAccent, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "D${log.day}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colorAccent,
                                    fontSize = 11.sp
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            // Log message
                            Text(
                                text = log.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

// 4. Custom Bottom Navigation
@Composable
fun VillageBottomNavigation(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit
) {
    NavigationBar(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceVariant
    ) {
        NavigationBarItem(
            selected = selectedTab == 0,
            onClick = { onTabSelected(0) },
            icon = { Icon(Icons.Default.Home, contentDescription = "Overview") },
            label = { Text("Hamlet") },
            modifier = Modifier.testTag("tab_overview")
        )
        NavigationBarItem(
            selected = selectedTab == 1,
            onClick = { onTabSelected(1) },
            icon = { Icon(Icons.Default.Build, contentDescription = "Construction") },
            label = { Text("Build") },
            modifier = Modifier.testTag("tab_construction")
        )
        NavigationBarItem(
            selected = selectedTab == 2,
            onClick = { onTabSelected(2) },
            icon = { Icon(Icons.Default.People, contentDescription = "Citizens") },
            label = { Text("Citizens") },
            modifier = Modifier.testTag("tab_citizens")
        )
        NavigationBarItem(
            selected = selectedTab == 3,
            onClick = { onTabSelected(3) },
            icon = { Icon(Icons.Default.Campaign, contentDescription = "Quests") },
            label = { Text("Quests") },
            modifier = Modifier.testTag("tab_quests")
        )
        NavigationBarItem(
            selected = selectedTab == 4,
            onClick = { onTabSelected(4) },
            icon = { Icon(Icons.Default.History, contentDescription = "Logs") },
            label = { Text("Chronicle") },
            modifier = Modifier.testTag("tab_chronicles")
        )
    }
}

@Composable
fun borderStroke() = androidx.compose.foundation.BorderStroke(
    width = 1.dp,
    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
)
