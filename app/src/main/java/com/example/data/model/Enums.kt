package com.example.data.model

enum class Rank(
    val code: String,
    val displayName: String,
    val minLevel: Int,
    val titlePrefix: String,
    val colorHex: Long
) {
    E("E", "E-Rank", 1, "Unawakened Novice", 0xFF64748B),
    D("D", "D-Rank", 5, "Rising Hunter", 0xFF10B981),
    C("C", "C-Rank", 12, "Focused Vanguard", 0xFF00D4FF),
    B("B", "B-Rank", 22, "Steel Disciplinarian", 0xFF3B82F6),
    A("A", "A-Rank", 35, "Elite Striker", 0xFF8B5CF6),
    S("S", "S-Rank", 50, "Shadow Sovereign", 0xFFC084FC),
    NATIONAL("N", "National Level", 75, "Monarch Ascendant", 0xFFFBBF24);

    companion object {
        fun forLevel(level: Int): Rank {
            return entries.lastOrNull { level >= it.minLevel } ?: E
        }

        fun nextRank(current: Rank): Rank? {
            val idx = entries.indexOf(current)
            return if (idx in 0 until entries.lastIndex) entries[idx + 1] else null
        }

        fun fromCode(code: String): Rank = entries.firstOrNull { it.code == code } ?: E
    }
}

enum class AttributeType(
    val code: String,
    val displayName: String,
    val shortDesc: String,
    val colorHex: Long
) {
    STR("STR", "Strength", "Physical power & training", 0xFFF43F5E),
    INT("INT", "Intelligence", "Learning, coding & reading", 0xFF00D4FF),
    VIT("VIT", "Vitality", "Sleep, hydration & health", 0xFF10B981),
    DISC("DISC", "Discipline", "Consistency & habit mastery", 0xFF8B5CF6),
    FOC("FOC", "Focus", "Deep work & concentration", 0xFF3B82F6),
    CHA("CHA", "Charisma", "Communication & presence", 0xFFFBBF24);

    companion object {
        fun fromCode(code: String): AttributeType = entries.firstOrNull { it.code == code } ?: DISC
    }
}

enum class QuestCategory(val displayName: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MAIN("Main"),
    SIDE("Side"),
    CUSTOM("Custom"),
    PENALTY("Penalty Zone");

    companion object {
        fun fromName(name: String): QuestCategory = entries.firstOrNull { it.name == name } ?: DAILY
    }
}

enum class QuestDifficulty(
    val displayName: String,
    val baseExp: Int,
    val statBonus: Int,
    val colorHex: Long
) {
    EASY("Easy", 50, 0, 0xFF10B981),
    NORMAL("Normal", 100, 1, 0xFF00D4FF),
    HARD("Hard", 200, 2, 0xFF8B5CF6),
    EXTREME("Extreme", 400, 3, 0xFFF43F5E);

    companion object {
        fun fromName(name: String): QuestDifficulty = entries.firstOrNull { it.name == name } ?: NORMAL
    }
}

enum class FocusMode(
    val label: String,
    val defaultMinutes: Int,
    val breakMinutes: Int,
    val description: String
) {
    SPRINT("Sprint 15", 15, 3, "Quick momentum burst"),
    POMODORO("Pomodoro 25", 25, 5, "Classic deep focus cycle"),
    DEEP_WORK("Deep 50", 50, 10, "Extended flow block"),
    CUSTOM("Custom", 35, 5, "Tailored lock-in timer");
}
