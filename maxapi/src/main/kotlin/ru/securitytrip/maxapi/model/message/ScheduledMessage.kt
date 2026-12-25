package ru.securitytrip.maxapi.model.message

import com.fasterxml.jackson.annotation.JsonUnwrapped
import ru.securitytrip.maxapi.model.user.User

/**
 * A pending message or channel post. Its [MessageBody.mid] changes when rescheduled
 * and again on delivery. The final id arrives in the `message_created` event.
 */
public data class ScheduledMessage(
    val sender: User? = null,
    val recipient: Recipient,
    /** Creation time in Unix milliseconds. */
    val timestamp: Long,
    val link: LinkedMessage? = null,
    val body: MessageBody? = null,
    val stat: MessageStat? = null,
    val url: String? = null,
    /** Planned delivery time in Unix milliseconds, if provided. */
    val scheduledAt: Long? = null,
)

internal data class ScheduledMessageRequest(
    @get:JsonUnwrapped val content: NewMessageBody,
    val scheduledAt: Long,
)

internal data class SendScheduledMessageResult(val message: ScheduledMessage)

internal data class ScheduledMessageList(val messages: List<ScheduledMessage> = emptyList())
