package com.votaseguro.auth.adapter.out.messaging;

import com.votaseguro.auth.application.port.out.AccountEventPublisherPort;
import com.votaseguro.auth.config.MessagingConfig;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Publishes account events to RabbitMQ as persistent JSON messages and waits for the broker confirmation,
 * so a lost connection is reported to the use case instead of silently dropping the welcome e-mail.
 */
@Component
class RabbitAccountEventPublisher implements AccountEventPublisherPort {

    static final long CONFIRM_TIMEOUT_MS = 5_000;

    private final RabbitTemplate rabbitTemplate;
    private final JsonMapper jsonMapper;

    RabbitAccountEventPublisher(RabbitTemplate rabbitTemplate, JsonMapper jsonMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public void publish(VoterAccountCreated event) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("eventId", event.eventId().toString());
        body.put("eventType", "VOTER_ACCOUNT_CREATED");
        body.put("occurredAt", event.occurredAt().toString());
        body.put("transactionId", event.transactionId());
        body.put("username", event.username());
        body.put("fullName", event.fullName());
        body.put("email", event.email());
        body.put("temporaryPassword", event.temporaryPassword());
        try {
            Message message = MessageBuilder.withBody(jsonMapper.writeValueAsString(body)
                            .getBytes(StandardCharsets.UTF_8))
                    .setContentType("application/json")
                    .setContentEncoding(StandardCharsets.UTF_8.name())
                    .setMessageId(event.eventId().toString())
                    .setHeader("X-Transaction-Id", event.transactionId())
                    .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                    .build();
            rabbitTemplate.invoke(operations -> {
                operations.send(MessagingConfig.ACCOUNTS_EXCHANGE, MessagingConfig.VOTER_CREATED_ROUTING_KEY,
                        message);
                operations.waitForConfirmsOrDie(CONFIRM_TIMEOUT_MS);
                return null;
            });
        } catch (AmqpException | JacksonException ex) {
            throw new EventPublicationException("Broker did not accept the event " + event.eventId(), ex);
        }
    }
}
