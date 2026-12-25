package ru.securitytrip.maxapi.model.attachment

/** A single file, optionally accompanied by one inline keyboard. */
public data class FileAttachmentRequest(
    val payload: UploadedInfo,
) : AttachmentRequest() {
    override val type: String get() = "file"

    public companion object {
        /** A file that is already in Max, by token. */
        @JvmStatic
        public fun ofToken(token: String): FileAttachmentRequest = FileAttachmentRequest(UploadedInfo(token))
    }
}
