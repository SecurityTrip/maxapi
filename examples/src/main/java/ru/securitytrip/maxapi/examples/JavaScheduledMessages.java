package ru.securitytrip.maxapi.examples;

import ru.securitytrip.maxapi.client.MaxClient;
import ru.securitytrip.maxapi.java.MaxBlockingClient;
import ru.securitytrip.maxapi.model.message.NewMessageBody;
import ru.securitytrip.maxapi.model.message.ScheduledMessage;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Schedule a reminder in a test dialog, move it, then cancel it before delivery. */
public final class JavaScheduledMessages {
    public static void main(String[] args) {
        long userId = Long.parseLong(System.getenv("MAX_TEST_USER_ID"));
        try (MaxClient client = new MaxClient(System.getenv("MAX_BOT_TOKEN"))) {
            checkScheduling(client.blocking(), userId);
        }
    }

    static void checkScheduling(MaxBlockingClient api, long userId) {
        long at = Instant.now().plusSeconds(3600).toEpochMilli();
        UUID key = UUID.randomUUID();
        ScheduledMessage post = api.sendScheduledMessage(NewMessageBody.text("Reminder"), at, userId, null, false, key);
        String id = Objects.requireNonNull(post.getBody()).getMid();
        try {
            ScheduledMessage moved = api.editScheduledMessage(id, NewMessageBody.text("New reminder"), at + 60_000);
            id = Objects.requireNonNull(moved.getBody()).getMid();
            System.out.println("Scheduled for " + Instant.ofEpochMilli(api.getScheduledMessageById(id).getScheduledAt()));
        } finally {
            if (!api.deleteScheduledMessage(id).getSuccess()) {
                throw new IllegalStateException("Cancellation failed");
            }
        }
    }
}
