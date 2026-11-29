package com.votaseguro.auth.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ topology for account events.
 *
 * <pre>
 * votaseguro.accounts (topic) --account.voter.created--> notification.voter-welcome (quorum queue, read by n8n)
 *                                                          | after 3 failed deliveries
 *                                                          v
 * votaseguro.accounts.dlx (direct) ---------------------> notification.voter-welcome.dlq (kept for review)
 * </pre>
 */
@Configuration
public class MessagingConfig {

    public static final String ACCOUNTS_EXCHANGE = "votaseguro.accounts";
    public static final String VOTER_CREATED_ROUTING_KEY = "account.voter.created";
    public static final String WELCOME_QUEUE = "notification.voter-welcome";
    public static final String DEAD_LETTER_EXCHANGE = "votaseguro.accounts.dlx";
    public static final String WELCOME_DEAD_LETTER_QUEUE = "notification.voter-welcome.dlq";
    static final int MAX_DELIVERIES = 3;

    private static final Logger log = LoggerFactory.getLogger(MessagingConfig.class);

    @Bean
    Declarables accountMessagingTopology() {
        TopicExchange accounts = new TopicExchange(ACCOUNTS_EXCHANGE, true, false);
        DirectExchange deadLetters = new DirectExchange(DEAD_LETTER_EXCHANGE, true, false);
        Queue welcome = QueueBuilder.durable(WELCOME_QUEUE)
                .quorum()
                .deliveryLimit(MAX_DELIVERIES)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(WELCOME_DEAD_LETTER_QUEUE)
                .build();
        Queue welcomeDeadLetters = QueueBuilder.durable(WELCOME_DEAD_LETTER_QUEUE).quorum().build();
        Binding welcomeBinding = BindingBuilder.bind(welcome).to(accounts).with(VOTER_CREATED_ROUTING_KEY);
        Binding deadLetterBinding = BindingBuilder.bind(welcomeDeadLetters).to(deadLetters)
                .with(WELCOME_DEAD_LETTER_QUEUE);
        return new Declarables(accounts, deadLetters, welcome, welcomeDeadLetters, welcomeBinding,
                deadLetterBinding);
    }

    /**
     * Declares the exchanges and queues as soon as the service starts, so n8n finds the welcome queue even
     * before the first account is created. A broker that is down does not stop the service: the topology is
     * declared again on the first successful connection.
     */
    @Bean
    ApplicationRunner declareMessagingTopology(AmqpAdmin amqpAdmin) {
        return args -> {
            try {
                if (amqpAdmin instanceof RabbitAdmin rabbitAdmin) {
                    rabbitAdmin.initialize();
                }
            } catch (RuntimeException ex) {
                log.warn("RabbitMQ is not reachable yet; queues will be declared on the first connection: {}",
                        ex.getMessage());
            }
        };
    }
}
