package ru.securitytrip.maxapi.model.update

import com.fasterxml.jackson.annotation.JsonIgnore
import ru.securitytrip.maxapi.model.message.ScheduledMessage
import ru.securitytrip.maxapi.model.user.User

/** A scheduled channel post was created. */
public data class ScheduledMessageCreatedUpdate(
    override val timestamp: Long,
    val message: ScheduledMessage,
    val userLocale: String? = null,
) : Update() {
    override val updateType: String get() = "scheduled_message_created"
    @get:JsonIgnore
    override val chatId: Long? get() = message.recipient.chatId
    @get:JsonIgnore
    override val user: User? get() = message.sender
}

/** A scheduled channel post was edited. */
public data class ScheduledMessageEditedUpdate(
    override val timestamp: Long,
    val message: ScheduledMessage,
) : Update() {
    override val updateType: String get() = "scheduled_message_edited"
    @get:JsonIgnore
    override val chatId: Long? get() = message.recipient.chatId
    @get:JsonIgnore
    override val user: User? get() = message.sender
}

/** A scheduled channel post was removed. */
public data class ScheduledMessageRemovedUpdate(
    override val timestamp: Long,
    val messageId: String,
    override val chatId: Long,
    val userId: Long,
) : Update() {
    override val updateType: String get() = "scheduled_message_removed"
    @get:JsonIgnore
    override val user: User? get() = null
}

/** A scheduled channel post was not delivered. */
public data class ScheduledMessageFailedUpdate(
    override val timestamp: Long,
    val messageId: String,
    override val chatId: Long,
    val userId: Long,
    /** 1 means MAX exhausted its delivery attempts. */
    val reason: Int? = null,
) : Update() {
    override val updateType: String get() = "scheduled_message_failed"
    @get:JsonIgnore
    override val user: User? get() = null
}
