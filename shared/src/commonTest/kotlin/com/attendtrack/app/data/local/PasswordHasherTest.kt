package com.attendtrack.app.data.local

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PasswordHasherTest {

    @Test
    fun hashAndVerify_acceptsMatchingPasswordAndRejectsWrongPassword() {
        val hash = PasswordHasher.hash("student123")
        assertTrue(PasswordHasher.verify("student123", hash))
        assertFalse(PasswordHasher.verify("wrongpass", hash))
        assertFalse(PasswordHasher.verify("student123", "malformed"))
    }
}
