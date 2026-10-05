package auditor.domain

import auditor.domain.model.ChannelRule
import auditor.domain.service.ChannelRuleValidator
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ChannelRuleValidatorTest {
    private val validator = ChannelRuleValidator()

    @Test
    fun `accepts a valid channel list`() {
        validator.validate(
            listOf(
                ChannelRule(id = "google", name = "Google"),
                ChannelRule(id = "internal", name = "Internal", requireGtin = false, allowMissingGtin = true),
            ),
        )
    }

    @Test
    fun `rejects an empty channel list`() {
        val error = assertFailsWith<IllegalArgumentException> { validator.validate(emptyList()) }
        assertTrue(error.message!!.contains("at least one channel"))
    }

    @Test
    fun `rejects duplicate channel ids`() {
        val error = assertFailsWith<IllegalArgumentException> {
            validator.validate(
                listOf(
                    ChannelRule(id = "dup", name = "One"),
                    ChannelRule(id = "dup", name = "Two"),
                ),
            )
        }
        assertTrue(error.message!!.contains("Duplicate"))
    }

    @Test
    fun `rejects duplicate channel ids after trimming`() {
        val error = assertFailsWith<IllegalArgumentException> {
            validator.validate(
                listOf(
                    ChannelRule(id = "dup", name = "One"),
                    ChannelRule(id = " dup ", name = "Two"),
                ),
            )
        }
        assertTrue(error.message!!.contains("Duplicate"))
    }

    @Test
    fun `rejects contradictory requireGtin and allowMissingGtin`() {
        val error = assertFailsWith<IllegalArgumentException> {
            validator.validate(
                listOf(
                    ChannelRule(
                        id = "bad",
                        name = "Bad",
                        requireGtin = true,
                        allowMissingGtin = true,
                    ),
                ),
            )
        }
        assertTrue(error.message!!.contains("cannot both require"))
    }

    @Test
    fun `rejects a blank required attribute`() {
        val error = assertFailsWith<IllegalArgumentException> {
            validator.validate(
                listOf(ChannelRule(id = "google", name = "Google", requiredAttributes = listOf(" "))),
            )
        }
        assertTrue(error.message!!.contains("blank required attribute"))
    }

    @Test
    fun `rejects duplicate required attributes case-insensitively`() {
        val error = assertFailsWith<IllegalArgumentException> {
            validator.validate(
                listOf(
                    ChannelRule(
                        id = "google",
                        name = "Google",
                        requiredAttributes = listOf("material", "Material"),
                    ),
                ),
            )
        }
        assertTrue(error.message!!.contains("duplicate required attribute"))
    }
}
