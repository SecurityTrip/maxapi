package ru.securitytrip.maxapi.examples

import kotlinx.coroutines.runBlocking
import ru.securitytrip.maxapi.test.BotTester
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScheduledMessagesTest {
    @Test
    fun `the Kotlin check and Java example leave no pending messages`(): Unit = runBlocking {
        BotTester().use { tester ->
            checkScheduling(tester.client, 77)
            assertTrue(tester.scheduledMessages.isEmpty())
            JavaScheduledMessages.checkScheduling(tester.client.blocking(), 77)
            assertTrue(tester.scheduledMessages.isEmpty())
            assertEquals(2, tester.calls.count { it.method == "DELETE" })
        }
    }
}
