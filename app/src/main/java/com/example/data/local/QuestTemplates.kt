package com.example.data.local

import com.example.data.model.AttributeType
import com.example.data.model.QuestCategory
import com.example.data.model.QuestDifficulty

data class QuestTemplate(
    val id: String,
    val pack: QuestPack,
    val title: String,
    val description: String,
    val category: QuestCategory,
    val difficulty: QuestDifficulty,
    val attribute: AttributeType,
    val targetCount: Int = 1
)

enum class QuestPack(val displayName: String, val accentHex: Long) {
    FITNESS("Fitness", 0xFFF43F5E),
    STUDY("Study", 0xFF38BDF8),
    MINDSET("Mindset", 0xFF10B981),
    SOCIAL("Social", 0xFFFBBF24)
}

object QuestTemplates {
    val all: List<QuestTemplate> = listOf(
        // Fitness
        QuestTemplate(
            id = "fit_squats",
            pack = QuestPack.FITNESS,
            title = "50 Bodyweight Squats",
            description = "Split into clean sets with steady breathing and full range.",
            category = QuestCategory.DAILY,
            difficulty = QuestDifficulty.NORMAL,
            attribute = AttributeType.STR,
            targetCount = 50
        ),
        QuestTemplate(
            id = "fit_walk",
            pack = QuestPack.FITNESS,
            title = "Brisk 20-Min Walk",
            description = "Step outside without scrolling and keep an energetic pace.",
            category = QuestCategory.DAILY,
            difficulty = QuestDifficulty.EASY,
            attribute = AttributeType.VIT,
            targetCount = 20
        ),
        QuestTemplate(
            id = "fit_core",
            pack = QuestPack.FITNESS,
            title = "Core Stability Hold",
            description = "Accumulate 3 minutes of plank or dead-bug holds.",
            category = QuestCategory.DAILY,
            difficulty = QuestDifficulty.HARD,
            attribute = AttributeType.STR,
            targetCount = 3
        ),
        QuestTemplate(
            id = "fit_stretch",
            pack = QuestPack.FITNESS,
            title = "Evening Mobility Reset",
            description = "Unwind neck, shoulders, hips, and hamstrings for 10 minutes.",
            category = QuestCategory.DAILY,
            difficulty = QuestDifficulty.EASY,
            attribute = AttributeType.VIT,
            targetCount = 10
        ),

        // Study
        QuestTemplate(
            id = "study_recall",
            pack = QuestPack.STUDY,
            title = "Active Recall Drill",
            description = "Write down key concepts from memory before checking notes.",
            category = QuestCategory.DAILY,
            difficulty = QuestDifficulty.NORMAL,
            attribute = AttributeType.INT,
            targetCount = 1
        ),
        QuestTemplate(
            id = "study_practice",
            pack = QuestPack.STUDY,
            title = "Skill Practice Sprint",
            description = "Build, solve, or practice one challenging problem for 40 minutes.",
            category = QuestCategory.DAILY,
            difficulty = QuestDifficulty.HARD,
            attribute = AttributeType.FOC,
            targetCount = 1
        ),
        QuestTemplate(
            id = "study_read",
            pack = QuestPack.STUDY,
            title = "Read 15 Non-Fiction Pages",
            description = "Read quietly with zero notifications and capture one takeaway.",
            category = QuestCategory.DAILY,
            difficulty = QuestDifficulty.EASY,
            attribute = AttributeType.INT,
            targetCount = 15
        ),
        QuestTemplate(
            id = "study_review",
            pack = QuestPack.STUDY,
            title = "Weekly Note Synthesis",
            description = "Organize the week's messy notes into one clear summary sheet.",
            category = QuestCategory.WEEKLY,
            difficulty = QuestDifficulty.NORMAL,
            attribute = AttributeType.INT,
            targetCount = 1
        ),

        // Mindset
        QuestTemplate(
            id = "mind_journal",
            pack = QuestPack.MINDSET,
            title = "3-Line Clear Mind Log",
            description = "Write 1 win, 1 lesson, and tomorrow's top priority.",
            category = QuestCategory.DAILY,
            difficulty = QuestDifficulty.EASY,
            attribute = AttributeType.DISC,
            targetCount = 3
        ),
        QuestTemplate(
            id = "mind_no_phone",
            pack = QuestPack.MINDSET,
            title = "First 30 Min Screen-Free",
            description = "Start the morning with water, light, and movement before feeds.",
            category = QuestCategory.DAILY,
            difficulty = QuestDifficulty.NORMAL,
            attribute = AttributeType.DISC,
            targetCount = 1
        ),
        QuestTemplate(
            id = "mind_sleep",
            pack = QuestPack.MINDSET,
            title = "Lights-Out Wind-Down",
            description = "Park devices 30 minutes before sleep to protect tomorrow's energy.",
            category = QuestCategory.DAILY,
            difficulty = QuestDifficulty.NORMAL,
            attribute = AttributeType.VIT,
            targetCount = 1
        ),
        QuestTemplate(
            id = "mind_clean",
            pack = QuestPack.MINDSET,
            title = "Workspace Reset",
            description = "Clear your desk and close unused tabs before deep work.",
            category = QuestCategory.SIDE,
            difficulty = QuestDifficulty.EASY,
            attribute = AttributeType.FOC,
            targetCount = 1
        ),

        // Social
        QuestTemplate(
            id = "soc_checkin",
            pack = QuestPack.SOCIAL,
            title = "Reach Out to a Friend",
            description = "Send a genuine voice note or message to someone you appreciate.",
            category = QuestCategory.SIDE,
            difficulty = QuestDifficulty.EASY,
            attribute = AttributeType.CHA,
            targetCount = 1
        ),
        QuestTemplate(
            id = "soc_gratitude",
            pack = QuestPack.SOCIAL,
            title = "Give Specific Appreciation",
            description = "Thank someone specifically for something helpful they did.",
            category = QuestCategory.DAILY,
            difficulty = QuestDifficulty.EASY,
            attribute = AttributeType.CHA,
            targetCount = 1
        ),
        QuestTemplate(
            id = "soc_listen",
            pack = QuestPack.SOCIAL,
            title = "Phone-Free Conversation",
            description = "Give someone your undivided attention for at least 15 minutes.",
            category = QuestCategory.SIDE,
            difficulty = QuestDifficulty.NORMAL,
            attribute = AttributeType.CHA,
            targetCount = 1
        ),
        QuestTemplate(
            id = "soc_lead",
            pack = QuestPack.SOCIAL,
            title = "Organize a Group Plan",
            description = "Take initiative to plan a study session, hangout, or workout.",
            category = QuestCategory.WEEKLY,
            difficulty = QuestDifficulty.NORMAL,
            attribute = AttributeType.CHA,
            targetCount = 1
        )
    )
}
