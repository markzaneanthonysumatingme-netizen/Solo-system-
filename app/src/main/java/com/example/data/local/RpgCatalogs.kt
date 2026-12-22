package com.example.data.local

import com.example.data.model.AttributeType

enum class ItemRarity(val displayName: String, val colorHex: Long, val sortOrder: Int) {
    COMMON("Common", 0xFF9AA4B2, 0),
    UNCOMMON("Uncommon", 0xFF22C55E, 1),
    RARE("Rare", 0xFF438BFF, 2),
    EPIC("Epic", 0xFF8B7CFF, 3),
    LEGENDARY("Legendary", 0xFFF59E0B, 4),
    MYTHIC("Mythic", 0xFFEF4444, 5),
    UNIQUE("Unique", 0xFF38BDF8, 6);

    companion object {
        fun fromName(name: String): ItemRarity = entries.firstOrNull { it.name == name } ?: COMMON
    }
}

enum class ItemCategory(val displayName: String) {
    WEAPON("Weapon"),
    ARMOR("Armor"),
    ACCESSORY("Accessory"),
    MATERIAL("Material"),
    CONSUMABLE("Consumable"),
    SPECIAL("Special")
}

data class ItemDefinition(
    val id: String,
    val name: String,
    val description: String,
    val rarity: ItemRarity,
    val category: ItemCategory,
    val statBonuses: Map<AttributeType, Int> = emptyMap(),
    val shopPrice: Int = 0 // 0 = not purchasable in shop
)

data class CraftingRecipe(
    val id: String,
    val resultItemId: String,
    val goldCost: Int,
    val ingredients: Map<String, Int>
)

data class EvolutionStage(
    val stage: Int,
    val name: String,
    val description: String,
    val minLevel: Int,
    val minQuests: Int,
    val minDungeons: Int,
    val colorHex: Long
)

data class SkillDefinition(
    val id: String,
    val category: String, // Physical, Intelligence, Focus, Discipline, Social
    val name: String,
    val description: String,
    val requiredLevel: Int,
    val pointCost: Int,
    val maxLevel: Int = 3
)

data class DungeonDefinition(
    val id: String,
    val name: String,
    val description: String,
    val difficulty: String,
    val recommendedLevel: Int,
    val stages: List<String>,
    val expReward: Int,
    val goldReward: Int,
    val dropItemId: String,
    val triggerType: String // ANY, FOCUS, TRAINING, HABIT, TASK
)

data class BossDefinition(
    val id: String,
    val name: String,
    val rank: String,
    val difficulty: String,
    val description: String,
    val requiredObjectives: Int,
    val expReward: Int,
    val goldReward: Int,
    val dropItemId: String,
    val shadowUnlockId: String? = null
)

data class ShadowDefinition(
    val id: String,
    val name: String,
    val rank: String,
    val rarity: ItemRarity,
    val description: String,
    val requirementText: String,
    val requiredLevel: Int = 1,
    val requiredDungeons: Int = 0,
    val requiredBossId: String? = null
)

object RpgCatalogs {

    val evolutionStages: List<EvolutionStage> = listOf(
        EvolutionStage(1, "Awakened", "First spark of self-mastery detected.", 1, 0, 0, 0xFF9AA4B2),
        EvolutionStage(2, "Beginner Hunter", "Consistent execution of daily protocols.", 4, 5, 0, 0xFF22C55E),
        EvolutionStage(3, "Experienced Hunter", "Disciplined routines across weeks.", 8, 15, 1, 0xFF438BFF),
        EvolutionStage(4, "Elite Hunter", "High focus output and gate mastery.", 15, 35, 3, 0xFF8B7CFF),
        EvolutionStage(5, "Master Hunter", "Relentless consistency under pressure.", 25, 70, 6, 0xFFF59E0B),
        EvolutionStage(6, "National Level", "Peak productivity and personal command.", 40, 120, 10, 0xFFEF4444),
        EvolutionStage(7, "Monarch", "Absolute sovereignty over habits and time.", 60, 200, 15, 0xFF38BDF8)
    )

    val items: List<ItemDefinition> = listOf(
        // Weapons
        ItemDefinition("wpn_iron_dagger", "Iron Dagger", "Reliable starter blade forged from discipline.", ItemRarity.COMMON, ItemCategory.WEAPON, mapOf(AttributeType.STR to 1), 80),
        ItemDefinition("wpn_cobalt_edge", "Cobalt Edge", "Honed steel that sharpens daily momentum.", ItemRarity.RARE, ItemCategory.WEAPON, mapOf(AttributeType.STR to 3, AttributeType.FOC to 2), 260),
        ItemDefinition("wpn_knight_blade", "Knight's Resolve", "Awarded to persistent dungeon clearers.", ItemRarity.EPIC, ItemCategory.WEAPON, mapOf(AttributeType.STR to 5, AttributeType.DISC to 3), 0),
        ItemDefinition("wpn_monarch_fang", "Monarch's Fang", "Mythic relic channeling pure focus.", ItemRarity.MYTHIC, ItemCategory.WEAPON, mapOf(AttributeType.STR to 8, AttributeType.FOC to 6, AttributeType.DISC to 4), 0),
        // Armor
        ItemDefinition("arm_scout_vest", "Scout Vest", "Lightweight frame supporting daily stamina.", ItemRarity.COMMON, ItemCategory.ARMOR, mapOf(AttributeType.VIT to 1), 75),
        ItemDefinition("arm_vanguard_coat", "Vanguard Coat", "Reinforced weave built for long focus streaks.", ItemRarity.UNCOMMON, ItemCategory.ARMOR, mapOf(AttributeType.VIT to 2, AttributeType.DISC to 1), 160),
        ItemDefinition("arm_aegis_plate", "Aegis Plate", "Resilient armor symbolizing unbreakable consistency.", ItemRarity.EPIC, ItemCategory.ARMOR, mapOf(AttributeType.VIT to 5, AttributeType.DISC to 4), 0),
        ItemDefinition("arm_sovereign_mantle", "Sovereign Mantle", "Legendary cloak woven from shadow essence.", ItemRarity.LEGENDARY, ItemCategory.ARMOR, mapOf(AttributeType.VIT to 7, AttributeType.CHA to 5, AttributeType.DISC to 4), 0),
        // Accessories
        ItemDefinition("acc_focus_band", "Focus Band", "Minimalist band keeping attention centered.", ItemRarity.UNCOMMON, ItemCategory.ACCESSORY, mapOf(AttributeType.FOC to 2), 140),
        ItemDefinition("acc_scholars_ring", "Scholar's Ring", "Engraved seal for deep learning sessions.", ItemRarity.RARE, ItemCategory.ACCESSORY, mapOf(AttributeType.INT to 3, AttributeType.FOC to 2), 240),
        ItemDefinition("acc_diplomat_seal", "Envoy Signet", "Boosts confidence and social resonance.", ItemRarity.RARE, ItemCategory.ACCESSORY, mapOf(AttributeType.CHA to 4), 220),
        ItemDefinition("acc_timekeeper_charm", "Chrono Charm", "Unique relic of disciplined time mastery.", ItemRarity.UNIQUE, ItemCategory.ACCESSORY, mapOf(AttributeType.FOC to 5, AttributeType.INT to 5, AttributeType.DISC to 3), 0),
        // Materials
        ItemDefinition("mat_essence_shard", "Essence Shard", "Raw energy crystallized from completed objectives.", ItemRarity.COMMON, ItemCategory.MATERIAL, shopPrice = 35),
        ItemDefinition("mat_mana_crystal", "Mana Crystal", "Refined crystal used in equipment crafting.", ItemRarity.UNCOMMON, ItemCategory.MATERIAL, shopPrice = 70),
        ItemDefinition("mat_shadow_core", "Shadow Core", "Dense core extracted from cleared bosses.", ItemRarity.RARE, ItemCategory.MATERIAL, shopPrice = 150),
        ItemDefinition("mat_monarch_sigil", "Monarch Sigil", "Rare emblem forged for apex gear.", ItemRarity.LEGENDARY, ItemCategory.MATERIAL, shopPrice = 0),
        // Consumables & Special
        ItemDefinition("con_exp_elixir", "Focus Elixir", "Use for +150 instant EXP boost.", ItemRarity.UNCOMMON, ItemCategory.CONSUMABLE, shopPrice = 120),
        ItemDefinition("con_stat_scroll", "Insight Scroll", "Use to gain +1 distributable stat point.", ItemRarity.EPIC, ItemCategory.SPECIAL, shopPrice = 320)
    )

    val itemById: Map<String, ItemDefinition> = items.associateBy { it.id }

    val recipes: List<CraftingRecipe> = listOf(
        CraftingRecipe("rcp_cobalt_edge", "wpn_cobalt_edge", 60, mapOf("mat_essence_shard" to 3, "mat_mana_crystal" to 1)),
        CraftingRecipe("rcp_knight_blade", "wpn_knight_blade", 140, mapOf("mat_mana_crystal" to 3, "mat_shadow_core" to 1)),
        CraftingRecipe("rcp_aegis_plate", "arm_aegis_plate", 150, mapOf("mat_essence_shard" to 4, "mat_mana_crystal" to 2, "mat_shadow_core" to 1)),
        CraftingRecipe("rcp_scholars_ring", "acc_scholars_ring", 80, mapOf("mat_essence_shard" to 2, "mat_mana_crystal" to 2)),
        CraftingRecipe("rcp_sovereign_mantle", "arm_sovereign_mantle", 260, mapOf("mat_shadow_core" to 3, "mat_monarch_sigil" to 1)),
        CraftingRecipe("rcp_monarch_fang", "wpn_monarch_fang", 320, mapOf("mat_mana_crystal" to 4, "mat_shadow_core" to 3, "mat_monarch_sigil" to 1))
    )

    val skills: List<SkillDefinition> = listOf(
        SkillDefinition("sk_iron_frame", "Physical", "Iron Frame", "+5% bonus training consistency mindset.", 1, 1),
        SkillDefinition("sk_endurance", "Physical", "Second Wind", "Master recovery pacing between sets.", 4, 1),
        SkillDefinition("sk_titan_drive", "Physical", "Titan Drive", "Peak physical habit dedication.", 8, 2),
        SkillDefinition("sk_quick_study", "Intelligence", "Active Recall", "Sharper retention in learning blocks.", 1, 1),
        SkillDefinition("sk_synthesis", "Intelligence", "Mental Model", "Connect ideas across domains faster.", 5, 1),
        SkillDefinition("sk_polymath", "Intelligence", "Polymath", "Sustained intellectual mastery.", 10, 2),
        SkillDefinition("sk_lockin", "Focus", "Tunnel Vision", "Enter deep work with less friction.", 1, 1),
        SkillDefinition("sk_flow_state", "Focus", "Flow Anchor", "Maintain focus across extended blocks.", 4, 1),
        SkillDefinition("sk_zero_drift", "Focus", "Zero Drift", "Eliminate distraction leaks.", 9, 2),
        SkillDefinition("sk_routine", "Discipline", "Daily Anchor", "Lock in core daily habits reliably.", 1, 1),
        SkillDefinition("sk_grit", "Discipline", "Unbroken Chain", "Bounce back swiftly after rest days.", 5, 1),
        SkillDefinition("sk_sovereign", "Discipline", "Self-Command", "Execute priorities without delay.", 12, 2),
        SkillDefinition("sk_presence", "Social", "Clear Voice", "Communicate ideas concisely.", 1, 1),
        SkillDefinition("sk_empathy", "Social", "Active Listening", "Strengthen trust in conversations.", 4, 1),
        SkillDefinition("sk_leadership", "Social", "Guild Presence", "Lead plans with calm confidence.", 10, 2)
    )

    val dungeons: List<DungeonDefinition> = listOf(
        DungeonDefinition(
            id = "dng_subway_gate",
            name = "Quiet Station Gate",
            description = "A calm E-Rank productivity gate built to kick off your routine.",
            difficulty = "E-Rank",
            recommendedLevel = 1,
            stages = listOf("Clear 1st objective", "Complete 2nd objective", "Exit gate"),
            expReward = 180,
            goldReward = 90,
            dropItemId = "mat_essence_shard",
            triggerType = "ANY"
        ),
        DungeonDefinition(
            id = "dng_archive_vault",
            name = "Scholar's Archive",
            description = "Focused study and task execution vault for sharp minds.",
            difficulty = "D-Rank",
            recommendedLevel = 3,
            stages = listOf("Enter archive", "Deep focus block", "Complete synthesis", "Seal vault"),
            expReward = 280,
            goldReward = 140,
            dropItemId = "mat_mana_crystal",
            triggerType = "FOCUS"
        ),
        DungeonDefinition(
            id = "dng_iron_foundry",
            name = "Iron Foundry",
            description = "Strength and endurance challenge driven by training sessions.",
            difficulty = "C-Rank",
            recommendedLevel = 6,
            stages = listOf("Warm-up gate", "Core circuit", "Strength push", "Cool-down clear"),
            expReward = 380,
            goldReward = 190,
            dropItemId = "mat_shadow_core",
            triggerType = "TRAINING"
        ),
        DungeonDefinition(
            id = "dng_habit_citadel",
            name = "Citadel of Rhythm",
            description = "Consistent daily habits unlock each floor of this spire.",
            difficulty = "B-Rank",
            recommendedLevel = 10,
            stages = listOf("Floor 1", "Floor 2", "Floor 3", "Floor 4", "Summit"),
            expReward = 500,
            goldReward = 260,
            dropItemId = "wpn_knight_blade",
            triggerType = "HABIT"
        ),
        DungeonDefinition(
            id = "dng_monarch_trial",
            name = "Sanctum of Mastery",
            description = "High-rank endurance gate combining all daily disciplines.",
            difficulty = "S-Rank",
            recommendedLevel = 20,
            stages = listOf("Threshold", "Focus trial", "Endurance trial", "Resolve trial", "Throne"),
            expReward = 900,
            goldReward = 500,
            dropItemId = "mat_monarch_sigil",
            triggerType = "ANY"
        )
    )

    val bosses: List<BossDefinition> = listOf(
        BossDefinition(
            id = "boss_procrastination",
            name = "Warden of Delay",
            rank = "D-Rank",
            difficulty = "Normal",
            description = "Defeated by completing 5 real-life objectives across tasks, habits, or quests.",
            requiredObjectives = 5,
            expReward = 320,
            goldReward = 160,
            dropItemId = "mat_mana_crystal",
            shadowUnlockId = "shd_scout"
        ),
        BossDefinition(
            id = "boss_distraction",
            name = "Echo of Noise",
            rank = "C-Rank",
            difficulty = "Hard",
            description = "Silenced after completing 8 deep work or focus-driven actions.",
            requiredObjectives = 8,
            expReward = 480,
            goldReward = 240,
            dropItemId = "mat_shadow_core",
            shadowUnlockId = "shd_iron"
        ),
        BossDefinition(
            id = "boss_inertia",
            name = "Goliath of Inertia",
            rank = "B-Rank",
            difficulty = "Hard",
            description = "Conquered through 12 logged activities and training sessions.",
            requiredObjectives = 12,
            expReward = 680,
            goldReward = 340,
            dropItemId = "arm_aegis_plate",
            shadowUnlockId = "shd_knight"
        ),
        BossDefinition(
            id = "boss_monarch_shadow",
            name = "Sovereign of Limits",
            rank = "S-Rank",
            difficulty = "Extreme",
            description = "Final test of mastery requiring 25 completed real-life actions.",
            requiredObjectives = 25,
            expReward = 1200,
            goldReward = 650,
            dropItemId = "acc_timekeeper_charm",
            shadowUnlockId = "shd_commander"
        )
    )

    val shadows: List<ShadowDefinition> = listOf(
        ShadowDefinition("shd_scout", "Vigil Scout", "D-Rank", ItemRarity.UNCOMMON, "Swift shadow representing your first broken barrier.", "Defeat Warden of Delay", requiredLevel = 1, requiredBossId = "boss_procrastination"),
        ShadowDefinition("shd_iron", "Iron Guard", "C-Rank", ItemRarity.RARE, "Steadfast protector symbolizing calm focus.", "Defeat Echo of Noise", requiredLevel = 3, requiredBossId = "boss_distraction"),
        ShadowDefinition("shd_scribe", "Silent Scribe", "C-Rank", ItemRarity.RARE, "Keeper of lessons and steady study habits.", "Reach Level 5", requiredLevel = 5),
        ShadowDefinition("shd_knight", "Crimson Knight", "B-Rank", ItemRarity.EPIC, "Relentless ally earned through sustained consistency.", "Defeat Goliath of Inertia", requiredLevel = 8, requiredBossId = "boss_inertia"),
        ShadowDefinition("shd_wyrm", "Horizon Wyrm", "A-Rank", ItemRarity.LEGENDARY, "Soaring emblem of cleared dungeons.", "Clear 3 dungeons", requiredLevel = 10, requiredDungeons = 3),
        ShadowDefinition("shd_commander", "Obsidian Commander", "S-Rank", ItemRarity.MYTHIC, "Apex shadow symbolizing complete self-command.", "Defeat Sovereign of Limits", requiredLevel = 15, requiredBossId = "boss_monarch_shadow")
    )

    fun evolutionFor(level: Int, totalQuests: Int, dungeonsCleared: Int): EvolutionStage {
        return evolutionStages.lastOrNull {
            level >= it.minLevel && totalQuests >= it.minQuests && dungeonsCleared >= it.minDungeons
        } ?: evolutionStages.first()
    }
}
