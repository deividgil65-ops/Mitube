package com.example

import com.example.model.SUPER_ADMIN_EMAIL
import com.example.model.VerifiedBadge
import com.example.model.isSuperAdminUser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun superAdminCheck_onlyMatchesVerifiedDeividEmail() {
    assertTrue(isSuperAdminUser(SUPER_ADMIN_EMAIL, isEmailVerified = true))
    assertTrue(isSuperAdminUser("DeividGil65@gmail.com", isEmailVerified = true))
    assertFalse(isSuperAdminUser(SUPER_ADMIN_EMAIL, isEmailVerified = false))
    assertFalse(isSuperAdminUser("otro@gmail.com", isEmailVerified = true))
    assertFalse(isSuperAdminUser(null, isEmailVerified = true))
  }

  @Test
  fun verifiedBadge_parsesSafeDefaults() {
    assertEquals(VerifiedBadge.GOLD, VerifiedBadge.fromRaw("GOLD"))
    assertEquals(VerifiedBadge.BLUE, VerifiedBadge.fromRaw("BLUE"))
    assertEquals(VerifiedBadge.NONE, VerifiedBadge.fromRaw("NONE"))
    assertEquals(VerifiedBadge.NONE, VerifiedBadge.fromRaw("UNKNOWN"))
    assertEquals(VerifiedBadge.NONE, VerifiedBadge.fromRaw(null))
  }
}
