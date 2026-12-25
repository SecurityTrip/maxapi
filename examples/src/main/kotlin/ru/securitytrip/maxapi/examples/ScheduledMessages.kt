package ru.securitytrip.maxapi.examples

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import ru.securitytrip.maxapi.client.MaxApiException
import ru.securitytrip.maxapi.client.MaxClient
import ru.securitytrip.maxapi.client.MaxClientConfig
import ru.securitytrip.maxapi.client.RateLimit
import ru.securitytrip.maxapi.model.message.NewMessageBody
import ru.securitytrip.maxapi.model.message.ScheduledMessage
import java.util.UUID

/** Exercise all five endpoints against a test dialog, cancelling pending messages even on failure. */
internal suspend fun checkScheduling(client: MaxClient, userId: Long) {
    val key = UUID.randomUUID()
    val at = System.currentTimeMillis() + 3_600_000
    val body = NewMessageBody.text("MAX API scheduling check $key")
    val pending = mutableSetOf<String>()
    fun remember(post: ScheduledMessage) = requireNotNull(post.body).mid.also { pending += it }
    try {
        val id = remember(client.sendScheduledMessage(body, at, userId, idempotencyKey = key))
        println("Scheduled a test message")
        val replay = remember(client.sendScheduledMessage(body, at, userId, idempotencyKey = key))
        check(replay == id) { "Replaying the same UUID created another message" }
        check(client.getScheduledMessageById(id).body?.text == body.text)
        check(client.getScheduledMessages(messageIds = listOf(id)).single().body?.mid == id)
        println("Verified idempotent replay and both reads")
        val moved = client.editScheduledMessage(id, NewMessageBody.text("Rescheduled check $key"), at + 60_000)
        val newId = remember(moved)
        if (id != newId) pending.remove(id)
        check(newId != id && client.getScheduledMessageById(newId).scheduledAt == at + 60_000)
        println("Verified rescheduling and the new message id")
    } finally {
        for (id in pending) check(client.deleteScheduledMessage(id).success) { "Cancellation failed" }
    }
    check(client.getScheduledMessages(messageIds = pending).isEmpty()) { "Cancelled message still pending" }
    println("Verified cancellation")
}

/** Opt in explicitly. Sends one message to the test user and verifies the final id in the dialog. */
private suspend fun checkDelivery(client: MaxClient, userId: Long) {
    val text = "Проверка отложенной доставки MAX API · ${UUID.randomUUID().toString().take(8)}"
    val at = System.currentTimeMillis() + 90_000
    val post = client.sendScheduledMessage(NewMessageBody.text(text), at, userId)
    val pendingId = requireNotNull(post.body).mid
    val chat = requireNotNull(post.recipient.chatId) { "No dialog id for delivery verification" }
    println("Waiting for scheduled delivery")
    delay((at - System.currentTimeMillis()).coerceAtLeast(0))
    repeat(12) {
        delay(5_000)
        val delivered = client.getMessages(chatId = chat, count = 10).firstOrNull { it.body?.text == text }
        if (delivered != null) {
            check(delivered.body?.mid != pendingId)
            println("Verified delivery with new id, timestamp offset ${delivered.timestamp - at} ms")
            return
        }
    }
    error("Delivery not observed within 60 seconds of the scheduled time")
}

fun main(args: Array<String>): Unit = runBlocking {
    val token = requireNotNull(System.getenv("MAX_BOT_TOKEN"))
    val userId = requireNotNull(System.getenv("MAX_TEST_USER_ID")).toLong()
    MaxClient(MaxClientConfig(token, rateLimit = RateLimit.MAX)).use { client ->
        try {
            client.getMyInfo()
            println("Bot authentication succeeded")
            checkScheduling(client, userId)
            if ("--deliver" in args) checkDelivery(client, userId)
        } catch (error: MaxApiException) {
            error("MAX HTTP ${error.httpStatus}, code ${error.errorCode}")
        }
    }
}
