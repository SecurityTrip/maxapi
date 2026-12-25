package ru.securitytrip.maxapi.micrometer

import io.micrometer.core.instrument.Counter
import io.micrometer.core.instrument.MeterRegistry
import io.micrometer.core.instrument.Timer
import ru.securitytrip.maxapi.events.MaxEventListener
import ru.securitytrip.maxapi.events.RequestEvent
import ru.securitytrip.maxapi.events.UpdateEvent
import ru.securitytrip.maxapi.events.WebhookResubscribeEvent
import ru.securitytrip.maxapi.model.message.Message
import ru.securitytrip.maxapi.model.update.MessageCreatedUpdate
import ru.securitytrip.maxapi.model.update.ScheduledMessageFailedUpdate
import java.time.Duration
import java.util.function.Function

/**
 * Records maxapi events as Micrometer meters:
 *
 * | Meter                             | Kind    | Tags                                                        |
 * |-----------------------------------|---------|-------------------------------------------------------------|
 * | `max.client.requests`             | timer   | `method`, `path` (like `/chats/{id}`), `status`, `outcome`, `retry` |
 * | `max.bot.updates`                 | timer   | `type` (update type), `handled`, `outcome`, `exception`     |
 * | `max.bot.webhook.resubscriptions` | counter | `outcome`, `exception`                                      |
 * | `max.bot.scheduled.failures`      | counter | `reason`                                                    |
 * | `max.bot.scheduled.delivery.delay` | timer   | none                                                        |
 *
 * `outcome` is `SUCCESS`, `CLIENT_ERROR`, `SERVER_ERROR` or `NETWORK_ERROR` for requests, and
 * `SUCCESS` or `ERROR` for updates and webhook subscriptions renewed after Max dropped them. `status` is `NONE` after a network error, `exception` is the
 * simple class name of the error or `none`.
 *
 * ```kotlin
 * val metrics = MaxMetrics(registry)
 * val client = MaxClient(MaxClientConfig(token, eventListener = metrics))
 * val bot = MaxBot(client, BotConfig(eventListener = metrics))
 * ```
 *
 * The Spring Boot starter creates it automatically when Micrometer and a `MeterRegistry` are present.
 */
public class MaxMetrics @JvmOverloads constructor(
    private val registry: MeterRegistry,
    /**
     * Resolves a published message to the planned Unix time in milliseconds, or null for an
     * unrelated message. MAX changes the mid on publication. Use an application correlation key
     * and consume it once to avoid recording a redelivery twice.
     */
    private val scheduledAt: Function<Message, Long?>? = null,
) : MaxEventListener {
    override fun onRequest(event: RequestEvent) {
        val status = event.status
        val outcome = when {
            status == null -> "NETWORK_ERROR"
            status < 400 -> "SUCCESS"
            status < 500 -> "CLIENT_ERROR"
            else -> "SERVER_ERROR"
        }
        Timer.builder(REQUESTS)
            .description("Requests to Max Bot API, one per attempt")
            .tag("method", event.method)
            .tag("path", event.path)
            .tag("status", if (status == null) "NONE" else status.toString())
            .tag("outcome", outcome)
            .tag("retry", (event.attempt > 0).toString())
            .register(registry)
            .record(event.duration)
    }

    override fun onUpdate(event: UpdateEvent) {
        val error = event.error
        Timer.builder(UPDATES)
            .description("Updates dispatched by the bot")
            .tag("type", event.update.updateType)
            .tag("handled", event.handled.toString())
            .tag("outcome", if (error == null) "SUCCESS" else "ERROR")
            .tag("exception", if (error == null) "none" else error.javaClass.simpleName)
            .register(registry)
            .record(event.duration)

        when (val update = event.update) {
            is ScheduledMessageFailedUpdate -> Counter.builder(SCHEDULED_FAILURES)
                .description("Failed scheduled delivery notifications from MAX")
                .tag("reason", when (update.reason) {
                    1 -> "attempts_exhausted"
                    null -> "unspecified"
                    else -> "other"
                })
                .register(registry)
                .increment()
            is MessageCreatedUpdate -> scheduledAt?.apply(update.message)?.let {
                recordScheduledDelivery(it, update.message.timestamp)
            }
            else -> Unit
        }
    }

    /**
     * Record a confirmed publication when the application correlates it outside the listener.
     * Both times are Unix milliseconds. Early deliveries have zero delay.
     */
    public fun recordScheduledDelivery(scheduledAt: Long, deliveredAt: Long) {
        require(scheduledAt >= 0 && deliveredAt >= 0)
        Timer.builder(SCHEDULED_DELAY)
            .description("Time from scheduled publication to confirmed delivery")
            .register(registry)
            .record(Duration.ofMillis((deliveredAt - scheduledAt).coerceAtLeast(0)))
    }

    override fun onWebhookResubscribe(event: WebhookResubscribeEvent) {
        val error = event.error
        Counter.builder(RESUBSCRIPTIONS)
            .description("Webhook subscriptions renewed after Max dropped them")
            .tag("outcome", if (error == null) "SUCCESS" else "ERROR")
            .tag("exception", if (error == null) "none" else error.javaClass.simpleName)
            .register(registry)
            .increment()
    }

    public companion object {
        /** Name of the request timer. */
        public const val REQUESTS: String = "max.client.requests"

        /** Name of the update timer. */
        public const val UPDATES: String = "max.bot.updates"

        /** Name of the counter of renewed webhook subscriptions. */
        public const val RESUBSCRIPTIONS: String = "max.bot.webhook.resubscriptions"

        /** Number of scheduled delivery failure events. */
        public const val SCHEDULED_FAILURES: String = "max.bot.scheduled.failures"

        /** Delay of correlated deliveries. */
        public const val SCHEDULED_DELAY: String = "max.bot.scheduled.delivery.delay"
    }
}
