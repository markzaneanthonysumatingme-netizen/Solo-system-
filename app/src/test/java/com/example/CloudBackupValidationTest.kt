package com.example

import com.example.data.backup.CloudBackupRepository
import com.example.util.BackupManager
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CloudBackupValidationTest {

    private fun validV3Backup(): JSONObject = JSONObject().apply {
        put("backupVersion", BackupManager.BACKUP_VERSION)
        put("exportedAt", 1_767_000_000_000L)
        put("profile", JSONObject().apply {
            put("name", "Alex")
            put("username", "alex")
            put("preferredCurrencyCode", "PHP")
        })
        put("habits", JSONArray().apply {
            put(JSONObject().apply {
                put("id", 1L)
                put("name", "Read")
                put("alarmSoundType", "SOFT_BELL")
            })
        })
        put("tasks", JSONArray().apply {
            put(JSONObject().apply {
                put("title", "Plan week")
            })
        })
        put("alarms", JSONArray().apply {
            put(JSONObject().apply {
                put("label", "Wake up")
                put("soundType", "SYSTEM_CHIME")
            })
        })
    }

    @Test
    fun readBackupInfo_validV3_parsesMetadataAndCounts() {
        val json = validV3Backup().toString()
        val result = BackupManager.readBackupInfo(json)
        assertTrue(result is BackupManager.BackupValidationResult.Valid)
        val info = (result as BackupManager.BackupValidationResult.Valid).info
        assertEquals(3, info.version)
        assertEquals(1_767_000_000_000L, info.exportedAtMs)
        assertEquals("Alex", info.profileName)
        assertEquals(3, info.totalRecords)
        assertEquals(1, info.sectionCounts["habits"])
        assertEquals(1, info.sectionCounts["tasks"])
        assertEquals(1, info.sectionCounts["alarms"])
        assertEquals(0, info.missingImportedSoundCount)
    }

    @Test
    fun readBackupInfo_legacyV2WithPlayer_isAccepted() {
        val json = JSONObject().apply {
            put("backupVersion", 2)
            put("player", JSONObject().put("name", "Legacy User"))
            put("habits", JSONArray())
        }.toString()
        val result = BackupManager.readBackupInfo(json)
        assertTrue(result is BackupManager.BackupValidationResult.Valid)
        val info = (result as BackupManager.BackupValidationResult.Valid).info
        assertEquals(2, info.version)
        assertEquals("Legacy User", info.profileName)
    }

    @Test
    fun readBackupInfo_rejectsMalformedMissingVersionAndBadTypes() {
        assertTrue(BackupManager.readBackupInfo("") is BackupManager.BackupValidationResult.Invalid)
        assertTrue(BackupManager.readBackupInfo("[]") is BackupManager.BackupValidationResult.Invalid)
        assertTrue(BackupManager.readBackupInfo("{bad json") is BackupManager.BackupValidationResult.Invalid)

        val missingVersion = validV3Backup().apply { remove("backupVersion") }.toString()
        assertTrue(BackupManager.readBackupInfo(missingVersion) is BackupManager.BackupValidationResult.Invalid)

        val unsupportedVersion = validV3Backup().apply { put("backupVersion", 99) }.toString()
        assertTrue(BackupManager.readBackupInfo(unsupportedVersion) is BackupManager.BackupValidationResult.Invalid)

        val badSectionType = validV3Backup().apply { put("habits", JSONObject()) }.toString()
        assertTrue(BackupManager.readBackupInfo(badSectionType) is BackupManager.BackupValidationResult.Invalid)

        val badProfileType = validV3Backup().apply { put("profile", "invalid") }.toString()
        assertTrue(BackupManager.readBackupInfo(badProfileType) is BackupManager.BackupValidationResult.Invalid)

        val badExportedAt = validV3Backup().apply { put("exportedAt", "yesterday") }.toString()
        assertTrue(BackupManager.readBackupInfo(badExportedAt) is BackupManager.BackupValidationResult.Invalid)
    }

    @Test
    fun readBackupInfo_rejectsAllForbiddenPasscodeFieldsInProfileAndPlayer() {
        val forbiddenKeys = listOf("passcodeHash", "passcodeSalt", "passcodeEnabled", "isSessionLocked")
        for (key in forbiddenKeys) {
            val profileJson = validV3Backup().apply {
                getJSONObject("profile").put(key, if (key.contains("Enabled") || key.contains("Locked")) true else "secret")
            }.toString()
            val profileResult = BackupManager.readBackupInfo(profileJson)
            assertTrue("Expected rejection for profile.$key", profileResult is BackupManager.BackupValidationResult.Invalid)
            assertTrue((profileResult as BackupManager.BackupValidationResult.Invalid).reason.contains(key))

            val playerJson = JSONObject().apply {
                put("backupVersion", 2)
                put("player", JSONObject().apply {
                    put("name", "Legacy")
                    put(key, if (key.contains("Enabled") || key.contains("Locked")) true else "secret")
                })
            }.toString()
            val playerResult = BackupManager.readBackupInfo(playerJson)
            assertTrue("Expected rejection for player.$key", playerResult is BackupManager.BackupValidationResult.Invalid)
        }
    }

    @Test
    fun sanitizeMissingImportedSounds_fallsBackSafelyAndKeepsExisting() {
        val backup = validV3Backup().apply {
            put("alarms", JSONArray().apply {
                put(JSONObject().put("label", "Missing").put("soundType", "imported:missing-uuid"))
                put(JSONObject().put("label", "Exists").put("soundType", "imported:local-uuid"))
                put(JSONObject().put("label", "BuiltIn").put("soundType", "RISE_TONE"))
            })
            put("habits", JSONArray().apply {
                put(JSONObject().put("id", 1L).put("name", "Run").put("alarmSoundType", "imported:gone"))
            })
            put("trainingRoutines", JSONArray().apply {
                put(JSONObject().put("name", "Leg Day").put("alarmSoundType", "imported:gone2"))
            })
            put("sleepSchedules", JSONArray().apply {
                put(JSONObject().apply {
                    put("id", 1L)
                    put("bedtimeSoundType", "imported:missing-bed")
                    put("wakeSoundType", "imported:missing-wake")
                })
            })
        }

        val info = (BackupManager.readBackupInfo(backup.toString(), setOf("local-uuid")) as BackupManager.BackupValidationResult.Valid).info
        assertEquals(5, info.missingImportedSoundCount)

        val sanitized = BackupManager.sanitizeMissingImportedSounds(backup.toString(), setOf("local-uuid"))
        assertEquals(5, sanitized.fallbackCount)
        val parsed = JSONObject(sanitized.sanitizedJson)
        assertEquals("SYSTEM_CHIME", parsed.getJSONArray("alarms").getJSONObject(0).getString("soundType"))
        assertEquals("imported:local-uuid", parsed.getJSONArray("alarms").getJSONObject(1).getString("soundType"))
        assertEquals("RISE_TONE", parsed.getJSONArray("alarms").getJSONObject(2).getString("soundType"))
        assertEquals("SOFT_BELL", parsed.getJSONArray("habits").getJSONObject(0).getString("alarmSoundType"))
        assertEquals("SYSTEM_CHIME", parsed.getJSONArray("trainingRoutines").getJSONObject(0).getString("alarmSoundType"))
        assertEquals("SOFT_BELL", parsed.getJSONArray("sleepSchedules").getJSONObject(0).getString("bedtimeSoundType"))
        assertEquals("RISE_TONE", parsed.getJSONArray("sleepSchedules").getJSONObject(0).getString("wakeSoundType"))
    }

    @Test
    fun validateCloudPayloadSize_enforcesCharAndUtf8ByteLimits() {
        val small = CloudBackupRepository.validateCloudPayloadSize(validV3Backup().toString())
        assertTrue(small.isValid)

        val empty = CloudBackupRepository.validateCloudPayloadSize("")
        assertFalse(empty.isValid)

        val exactLimit = "a".repeat(CloudBackupRepository.MAX_BACKUP_CHARS)
        assertTrue(CloudBackupRepository.validateCloudPayloadSize(exactLimit).isValid)

        val overChars = "a".repeat(CloudBackupRepository.MAX_BACKUP_CHARS + 1)
        val overCharsRes = CloudBackupRepository.validateCloudPayloadSize(overChars)
        assertFalse(overCharsRes.isValid)
        assertTrue(overCharsRes.message.orEmpty().contains("Export Backup (JSON)"))

        // 250,000 emojis = 500,000 UTF-16 chars (<= 900,000 chars) but 1,000,000 UTF-8 bytes (> 900,000 bytes)
        val overUtf8 = "😀".repeat(250_000)
        assertTrue(overUtf8.length <= CloudBackupRepository.MAX_BACKUP_CHARS)
        assertTrue(overUtf8.toByteArray(Charsets.UTF_8).size > CloudBackupRepository.MAX_BACKUP_UTF8_BYTES)
        val overUtf8Res = CloudBackupRepository.validateCloudPayloadSize(overUtf8)
        assertFalse(overUtf8Res.isValid)
        assertTrue(overUtf8Res.message.orEmpty().contains("900 KB"))
    }
}
