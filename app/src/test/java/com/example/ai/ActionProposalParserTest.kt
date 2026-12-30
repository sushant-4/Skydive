package com.example.ai

import com.example.automation.ActionRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ActionProposalParserTest {

    @Test
    fun `parses proposal when a parameter contains a closing brace`() {
        val result = ActionProposalParser.parse(
            """<action_proposal>{"actionId":"share_text","params":{"text":"Share {this} JSON"}}</action_proposal>"""
        )

        assertNotNull(result.proposal)
        assertEquals("Share {this} JSON", result.proposal?.params?.get("text"))
        assertEquals(ActionRegistry.find("share_text")?.displayName, result.proposal?.title)
    }
}
