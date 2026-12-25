package ru.securitytrip.maxapi.model.update

import com.fasterxml.jackson.annotation.JsonIgnore
import com.fasterxml.jackson.annotation.JsonInclude
import ru.securitytrip.maxapi.model.user.User

/** A comment was deleted. Requires the `read_all_messages` permission in the channel. */
public data class CommentRemovedUpdate(
    override val timestamp: Long,
    val messageId: String,
    override val chatId: Long,
    /** Legacy primitive accessor. Zero means no user. Prefer [userIdOrNull]. */
    @get:JsonInclude(JsonInclude.Include.NON_DEFAULT)
    val userId: Long = 0,
    val postId: String,
) : Update() {
    override val updateType: String get() = "comment_removed"
    /** Absent when the comment was posted on behalf of the channel. */
    @get:JsonIgnore
    public val userIdOrNull: Long? get() = userId.takeUnless { it == 0L }

    @get:JsonIgnore
    override val user: User? get() = null
}
