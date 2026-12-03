package ntu.ntth.grandsoniq.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalDataSecurityTest {

    @Test
    fun `requireSelfOwner allows authenticated owner only and blocks unauthenticated or third party`() {
        assertEquals("uid_owner_01", PersonalDataSecurityGuard.requireSelfOwner("uid_owner_01", "uid_owner_01"))
        assertEquals("uid_owner_01", PersonalDataSecurityGuard.requireSelfOwner("  uid_owner_01 ", null))

        assertThrows(SecurityException::class.java) {
            PersonalDataSecurityGuard.requireSelfOwner(null, "uid_owner_01")
        }
        assertThrows(SecurityException::class.java) {
            PersonalDataSecurityGuard.requireSelfOwner("", "uid_owner_01")
        }
        assertThrows(SecurityException::class.java) {
            PersonalDataSecurityGuard.requireSelfOwner("uid_other_02", "uid_owner_01")
        }
    }

    @Test
    fun `isValidDeletionPhrase validates exact confirmation text`() {
        assertTrue(PersonalDataSecurityGuard.isValidDeletionPhrase("XOA TAI KHOAN"))
        assertTrue(PersonalDataSecurityGuard.isValidDeletionPhrase("  xoa tai khoan  "))

        assertFalse(PersonalDataSecurityGuard.isValidDeletionPhrase("DELETE"))
        assertFalse(PersonalDataSecurityGuard.isValidDeletionPhrase("XOA"))
        assertFalse(PersonalDataSecurityGuard.isValidDeletionPhrase(""))
    }

    @Test
    fun `deletion policy info covers active subscriptions legal retention and Firebase layers`() {
        val policy = AccountDeletionPolicyInfo()
        assertTrue(policy.firestoreDeletionNote.contains("Firestore", ignoreCase = true) || policy.firestoreDeletionNote.contains("users"))
        assertTrue(policy.storageDeletionNote.contains("Storage"))
        assertTrue(policy.authDeletionNote.contains("Firebase Authentication"))
        assertTrue(policy.activeSubscriptionPolicyNote.contains("hủy", ignoreCase = true))
        assertTrue(policy.legalRetentionPolicyNote.contains("5 năm"))
    }
}
