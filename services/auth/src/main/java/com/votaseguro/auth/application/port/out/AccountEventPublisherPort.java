package com.votaseguro.auth.application.port.out;

import java.time.Instant;
import java.util.UUID;

/**
 * Outbound port that announces account events to other services. The welcome e-mail is sent by n8n (and,
 * later, by the Notification service) when it receives {@link VoterAccountCreated}.
 */
public interface AccountEventPublisherPort {

    /**
     * @throws EventPublicationException when the broker does not confirm the message
     */
    void publish(VoterAccountCreated event);

    /**
     * Event published when a voter account is created or its welcome message is resent. It carries the
     * temporary password because it is the only way to hand it to the voter; it is never stored.
     */
    record VoterAccountCreated(UUID eventId, Instant occurredAt, String transactionId, String username,
                               String fullName, String email, String temporaryPassword) {

        @Override
        public String toString() {
            return "VoterAccountCreated[eventId=" + eventId + ", username=" + username + ", temporaryPassword=***]";
        }
    }

    class EventPublicationException extends RuntimeException {

        public EventPublicationException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
