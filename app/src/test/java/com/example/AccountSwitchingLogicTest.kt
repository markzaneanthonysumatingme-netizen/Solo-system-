package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.auth.AccountProfileSeparationStore
import com.example.data.auth.GoogleAccountInfo
import com.example.data.auth.ProfileIdentitySnapshot
import com.example.data.model.UserProfileEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class AccountSwitchingLogicTest {

    private lateinit var context: Context
    private lateinit var store: AccountProfileSeparationStore
    private lateinit var aliceAvatar: File
    private lateinit var guestAvatar: File

    private val aliceAccount = GoogleAccountInfo(
        uid = "uid-alice",
        displayName = "Alice Google",
        email = "alice@gmail.com",
        providerIds = setOf("google.com")
    )

    private val bobAccount = GoogleAccountInfo(
        uid = "uid-bob",
        displayName = "Bob Email",
        email = "bob@example.com",
        providerIds = setOf("password")
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("system_profile_separation_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        store = AccountProfileSeparationStore(context)
        val avatarDir = File(context.filesDir, "test_avatars").apply { mkdirs() }
        aliceAvatar = File(avatarDir, "alice.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        guestAvatar = File(avatarDir, "guest.jpg").apply { writeBytes(byteArrayOf(4, 5, 6)) }
    }

    @Test
    fun switchFromGoogleToGuest_clearsIdentityAndKeepsLocalStatsAndAvatarFile() {
        val aliceProfile = UserProfileEntity(
            name = "Alice Google",
            username = "alice_g",
            email = "alice@gmail.com",
            avatarIndex = 5,
            customAvatarPath = aliceAvatar.absolutePath,
            streakDays = 14,
            totalFocusMinutes = 420,
            preferredCurrencyCode = "USD"
        )

        val guestSnapshot = store.transitionToGuestIdentity(
            currentProfile = aliceProfile,
            outgoingOwnerUid = aliceAccount.uid
        )
        val guestProfile = guestSnapshot.applyTo(aliceProfile)

        assertTrue(store.isGuestModeActive())
        assertEquals("User", guestProfile.name)
        assertEquals("", guestProfile.username)
        assertEquals("", guestProfile.email)
        assertEquals(0, guestProfile.avatarIndex)
        assertEquals("", guestProfile.customAvatarPath)

        // Unrelated local data / stats remain completely untouched.
        assertEquals(14, guestProfile.streakDays)
        assertEquals(420, guestProfile.totalFocusMinutes)
        assertEquals("USD", guestProfile.preferredCurrencyCode)

        // Alice's avatar file is preserved on disk for signing back in later.
        assertTrue(aliceAvatar.exists())
        assertEquals(aliceAvatar.absolutePath, store.loadAccountIdentity(aliceAccount.uid)?.customAvatarPath)
    }

    @Test
    fun switchGoogleToGuestAndBack_keepsBothProfilesStrictlySeparate() {
        val aliceProfile = UserProfileEntity(
            name = "Alice Google",
            username = "alice_g",
            email = "alice@gmail.com",
            avatarIndex = 4,
            customAvatarPath = aliceAvatar.absolutePath
        )

        // 1. Alice -> Guest
        val initialGuest = store.transitionToGuestIdentity(aliceProfile, aliceAccount.uid)
            .applyTo(aliceProfile)
        assertEquals("User", initialGuest.name)
        assertEquals("", initialGuest.customAvatarPath)

        // 2. Guest customizes their own profile & avatar
        val editedGuest = initialGuest.copy(
            name = "Guest Sam",
            username = "local_sam",
            avatarIndex = 2,
            customAvatarPath = guestAvatar.absolutePath
        )

        // 3. Guest -> back to Alice
        val restoredAlice = store.transitionToAccountIdentity(
            currentProfile = editedGuest,
            incomingAccount = aliceAccount,
            previousOwnerUid = aliceAccount.uid
        )!!.applyTo(editedGuest)

        assertFalse(store.isGuestModeActive())
        assertEquals("Alice Google", restoredAlice.name)
        assertEquals("alice_g", restoredAlice.username)
        assertEquals("alice@gmail.com", restoredAlice.email)
        assertEquals(4, restoredAlice.avatarIndex)
        assertEquals(aliceAvatar.absolutePath, restoredAlice.customAvatarPath)

        // 4. Alice edits her own name, then switches back to Guest again
        val editedAlice = restoredAlice.copy(name = "Alice Updated")
        val restoredGuest = store.transitionToGuestIdentity(
            currentProfile = editedAlice,
            outgoingOwnerUid = aliceAccount.uid
        ).applyTo(editedAlice)

        assertTrue(store.isGuestModeActive())
        assertEquals("Guest Sam", restoredGuest.name)
        assertEquals("local_sam", restoredGuest.username)
        assertEquals("", restoredGuest.email)
        assertEquals(2, restoredGuest.avatarIndex)
        assertEquals(guestAvatar.absolutePath, restoredGuest.customAvatarPath)

        // Alice's updated name is saved for Alice without affecting Guest.
        assertEquals("Alice Updated", store.loadAccountIdentity(aliceAccount.uid)?.name)
    }

    @Test
    fun switchFromGuestToDifferentAccount_doesNotLeakGuestIdentity() {
        val guestProfile = UserProfileEntity(
            name = "Guest Sam",
            username = "local_sam",
            email = "",
            avatarIndex = 3,
            customAvatarPath = guestAvatar.absolutePath
        )
        store.setGuestModeActive(true)
        store.saveGuestIdentity(ProfileIdentitySnapshot.fromProfile(guestProfile))

        val bobIdentity = store.transitionToAccountIdentity(
            currentProfile = guestProfile,
            incomingAccount = bobAccount,
            previousOwnerUid = ""
        )!!.applyTo(guestProfile)

        assertFalse(store.isGuestModeActive())
        assertEquals("Bob Email", bobIdentity.name)
        assertEquals("", bobIdentity.username)
        assertEquals("bob@example.com", bobIdentity.email)
        assertEquals(0, bobIdentity.avatarIndex)
        assertEquals("", bobIdentity.customAvatarPath)

        // Guest identity stays intact.
        assertEquals("Guest Sam", store.loadGuestIdentity().name)
        assertEquals(guestAvatar.absolutePath, store.loadGuestIdentity().customAvatarPath)
    }

    @Test
    fun applyTo_clearsMissingAvatarPathSafely() {
        val missingPath = File(context.filesDir, "test_avatars/does_not_exist.jpg").absolutePath
        val snapshot = ProfileIdentitySnapshot(
            name = "Alice",
            email = "alice@gmail.com",
            customAvatarPath = missingPath
        )
        val result = snapshot.applyTo(UserProfileEntity())
        assertEquals("", result.customAvatarPath)
        assertEquals("Alice", result.name)
        assertEquals("alice@gmail.com", result.email)
    }
}
