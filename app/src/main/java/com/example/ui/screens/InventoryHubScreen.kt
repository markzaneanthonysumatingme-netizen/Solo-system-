package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ItemCategory
import com.example.data.local.ItemDefinition
import com.example.data.local.ItemRarity
import com.example.data.local.RpgCatalogs
import com.example.data.model.InventoryItemEntity
import com.example.data.model.PlayerProfileEntity
import com.example.data.model.ShadowUnlockEntity
import com.example.ui.components.MinimalSegmentedTabs
import com.example.ui.theme.SoloColors

@Composable
fun InventoryHubScreen(
    player: PlayerProfileEntity,
    inventory: List<InventoryItemEntity>,
    shadows: List<ShadowUnlockEntity>,
    onEquipItem: (ItemDefinition) -> Unit,
    onUseConsumable: (String) -> Unit,
    onBuyItem: (ItemDefinition) -> Unit,
    onCraftRecipe: (String) -> Unit
) {
    val palette = SoloColors
    var tabIndex by remember { mutableStateOf(0) } // 0=Gear, 1=Codex, 2=Craft, 3=Shop, 4=Shadows
    val qtyById = remember(inventory) { inventory.associate { it.itemId to it.quantity } }

    Column(modifier = Modifier.fillMaxSize()) {
        // Gold header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Inventory", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
            Surface(
                color = palette.surface,
                border = BorderStroke(1.dp, palette.borderSubtle),
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = "${player.gold} Gold",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        MinimalSegmentedTabs(
            tabs = listOf("Gear", "Codex", "Craft", "Shop", "Shadows"),
            selectedIndex = tabIndex,
            onSelect = { tabIndex = it },
            scrollable = true,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )

        when (tabIndex) {
            0 -> OwnedGearTab(player, inventory, onEquipItem, onUseConsumable)
            1 -> CodexTab(inventory)
            2 -> CraftTab(player, qtyById, onCraftRecipe)
            3 -> ShopTab(player, qtyById, onBuyItem)
            4 -> ShadowsTab(shadows)
        }
    }
}

@Composable
private fun OwnedGearTab(
    player: PlayerProfileEntity,
    inventory: List<InventoryItemEntity>,
    onEquipItem: (ItemDefinition) -> Unit,
    onUseConsumable: (String) -> Unit
) {
    val palette = SoloColors
    var rarityFilter by remember { mutableStateOf<ItemRarity?>(null) }
    val owned = remember(inventory, rarityFilter) {
        inventory
            .filter { it.quantity > 0 }
            .mapNotNull { entry -> RpgCatalogs.itemById[entry.itemId]?.let { it to entry.quantity } }
            .filter { (def, _) -> rarityFilter == null || def.rarity == rarityFilter }
            .sortedByDescending { (def, _) -> def.rarity.sortOrder }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(selected = rarityFilter == null, onClick = { rarityFilter = null }, label = { Text("All") })
                ItemRarity.entries.forEach { r ->
                    FilterChip(selected = rarityFilter == r, onClick = { rarityFilter = r }, label = { Text(r.displayName) })
                }
            }
        }
        if (owned.isEmpty()) {
            item {
                Surface(
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Your bag is empty. Complete quests, dungeons, and bosses or visit the Shop with earned Gold.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(owned, key = { it.first.id }) { (def, qty) ->
                val isEquipped = def.id == player.equippedWeaponId ||
                    def.id == player.equippedArmorId ||
                    def.id == player.equippedAccessoryId
                val rColor = Color(def.rarity.colorHex)
                Surface(
                    color = palette.surface,
                    border = BorderStroke(1.dp, if (isEquipped) palette.primary else palette.borderSubtle),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(def.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                            Text("${def.rarity.displayName} · ${def.category.displayName} · ×$qty", style = MaterialTheme.typography.labelSmall, color = rColor)
                            if (def.statBonuses.isNotEmpty()) {
                                Text(def.statBonuses.entries.joinToString(" · ") { "${it.key.code} +${it.value}" }, style = MaterialTheme.typography.labelSmall, color = palette.primary)
                            } else {
                                Text(def.description, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        when (def.category) {
                            ItemCategory.WEAPON, ItemCategory.ARMOR, ItemCategory.ACCESSORY -> {
                                OutlinedButton(onClick = { onEquipItem(def) }, modifier = Modifier.height(48.dp)) {
                                    Text(if (isEquipped) "Unequip" else "Equip")
                                }
                            }
                            ItemCategory.CONSUMABLE, ItemCategory.SPECIAL -> {
                                Button(
                                    onClick = { onUseConsumable(def.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = Color.White),
                                    modifier = Modifier.height(48.dp)
                                ) { Text("Use") }
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CodexTab(inventory: List<InventoryItemEntity>) {
    val palette = SoloColors
    val discovered = remember(inventory) { inventory.map { it.itemId }.toSet() }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Discovered: ${discovered.size} / ${RpgCatalogs.items.size}", style = MaterialTheme.typography.labelLarge, color = palette.primary)
        }
        items(RpgCatalogs.items, key = { it.id }) { def ->
            val found = discovered.contains(def.id)
            Surface(
                color = palette.surface,
                border = BorderStroke(1.dp, palette.borderSubtle),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (found) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                        contentDescription = if (found) "Discovered" else "Undiscovered",
                        tint = if (found) Color(def.rarity.colorHex) else palette.textMuted,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (found) def.name else "Undiscovered ${def.category.displayName}", style = MaterialTheme.typography.titleMedium, color = if (found) palette.textPrimary else palette.textMuted)
                        Text("${def.rarity.displayName} · ${if (found) def.description else "Earn from quests, shop, crafting, or dungeons."}", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun CraftTab(
    player: PlayerProfileEntity,
    qtyById: Map<String, Int>,
    onCraftRecipe: (String) -> Unit
) {
    val palette = SoloColors
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(RpgCatalogs.recipes, key = { it.id }) { rcp ->
            val outDef = RpgCatalogs.itemById[rcp.resultItemId] ?: return@items
            val hasGold = player.gold >= rcp.goldCost
            val hasMats = rcp.ingredients.all { (id, need) -> (qtyById[id] ?: 0) >= need }
            val canCraft = hasGold && hasMats
            Surface(
                color = palette.surface,
                border = BorderStroke(1.dp, palette.borderSubtle),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(outDef.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                            Text("${outDef.rarity.displayName} · ${outDef.statBonuses.entries.joinToString(" · ") { "${it.key.code} +${it.value}" }}", style = MaterialTheme.typography.labelSmall, color = Color(outDef.rarity.colorHex))
                        }
                        Button(
                            onClick = { onCraftRecipe(rcp.id) },
                            enabled = canCraft,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = Color.White),
                            modifier = Modifier.height(48.dp).testTag("craft_${rcp.id}")
                        ) { Text("Craft") }
                    }
                    Text(
                        text = rcp.ingredients.entries.joinToString("  ·  ") { (id, need) ->
                            val nm = RpgCatalogs.itemById[id]?.name ?: id
                            "$nm ${qtyById[id] ?: 0}/$need"
                        } + "  ·  ${rcp.goldCost}G",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (canCraft) palette.textPrimary else palette.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun ShopTab(
    player: PlayerProfileEntity,
    qtyById: Map<String, Int>,
    onBuyItem: (ItemDefinition) -> Unit
) {
    val palette = SoloColors
    val stock = remember { RpgCatalogs.items.filter { it.shopPrice > 0 } }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Purchase gear, materials, and elixirs using earned in-app Gold only.", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        }
        items(stock, key = { it.id }) { def ->
            val canAfford = player.gold >= def.shopPrice
            Surface(
                color = palette.surface,
                border = BorderStroke(1.dp, palette.borderSubtle),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${def.name} (Owned: ${qtyById[def.id] ?: 0})", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Text("${def.rarity.displayName} · ${def.category.displayName} · ${def.description}", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onBuyItem(def) },
                        enabled = canAfford,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = Color.White),
                        modifier = Modifier.height(48.dp).testTag("buy_${def.id}")
                    ) { Text("${def.shopPrice}G") }
                }
            }
        }
    }
}

@Composable
private fun ShadowsTab(shadows: List<ShadowUnlockEntity>) {
    val palette = SoloColors
    val unlockedSet = remember(shadows) { shadows.filter { it.isUnlocked }.map { it.shadowId }.toSet() }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Collected Shadows: ${unlockedSet.size} / ${RpgCatalogs.shadows.size}", style = MaterialTheme.typography.labelLarge, color = palette.secondary)
        }
        items(RpgCatalogs.shadows, key = { it.id }) { shd ->
            val unlocked = unlockedSet.contains(shd.id)
            Surface(
                color = palette.surface,
                border = BorderStroke(1.dp, if (unlocked) palette.secondary.copy(alpha = 0.5f) else palette.borderSubtle),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (unlocked) Icons.Rounded.AutoAwesome else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = if (unlocked) palette.secondary else palette.textMuted,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(shd.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = if (unlocked) palette.textPrimary else palette.textMuted)
                        Text("${shd.rank} · ${shd.rarity.displayName}", style = MaterialTheme.typography.labelSmall, color = Color(shd.rarity.colorHex))
                        Text(if (unlocked) shd.description else "Unlock: ${shd.requirementText}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                    }
                }
            }
        }
    }
}
