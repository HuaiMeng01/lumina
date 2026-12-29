package com.lumina.chat.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UserProfileEmailTest {

    @Test
    fun acceptsCommonValidEmails() {
        listOf(
            "lumina@example.com",
            "user.name+tag@sub.domain.co.uk",
            "a_b%c-d@example.cn",
            "  lumina@example.com  ",
        ).forEach { email ->
            assertTrue("should accept $email", UserProfile.isValidEmail(email))
            assertNull(UserProfile.emailError(email))
        }
    }

    @Test
    fun rejectsMalformedEmails() {
        listOf(
            "",
            "   ",
            "lumina",
            "lumina@",
            "@example.com",
            "lumina@example",
            "lumina@example.c",
            "lumina@@example.com",
            "lumina@example..com",
            ".lumina@example.com",
            "lumina.@example.com",
            "lumina..name@example.com",
            "lumi na@example.com",
            "lumina@-example.com",
            "lumina@example-.com",
            "lumina@example.com.",
            "a".repeat(55) + "@example.com",
        ).forEach { email ->
            assertFalse("should reject $email", UserProfile.isValidEmail(email))
        }
    }

    @Test
    fun emailErrorMessages() {
        assertEquals("请输入邮箱", UserProfile.emailError("  "))
        assertEquals("邮箱格式不正确", UserProfile.emailError("lumina@"))
        assertNull(UserProfile.emailError("lumina@example.com"))
    }
}