package com.example.grader_worker.rabbitmq;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;


import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;


@Configuration
public class RabbitMQConfig {
    private static final String EXCHANGE = "submission.exchange";
    private static final String QUEUE = "submission.queue";
    private static final String ROUTING_KEY = "submission.key";
    private static final String DLX_EXCHANGE = "submission.dlx";
    public static final String DLQ = "submission.dlq";
    private static final String DLQ_ROUTING_KEY = "submission.dead";

    public static final String SUBMISSION_STATUS_QUEUE = "submission.status.queue";
    public static final String SUBMISSION_STATUS_EXCHANGE = "submission.status.exchange";
    public static final String SUBMISSION_STATUS_KEY = "submission.status.key";

    public static final String SUBMISSION_RESULT_QUEUE = "submission.result.queue";
    public static final String SUBMISSION_RESULT_EXCHANGE = "submission.result.exchange";
    public static final String SUBMISSION_RESULT_KEY = "submission.result.key";

    @Bean
    public DirectExchange exchange() {
        return new DirectExchange(EXCHANGE);
    }

    @Bean
    public DirectExchange dlxExchange() {
        return new DirectExchange(DLX_EXCHANGE);
    }

    @Bean
    public DirectExchange submissionStatusExchange() {
        return new DirectExchange(SUBMISSION_STATUS_EXCHANGE);
    }
   

    @Bean
    public Queue dlq() {
        return QueueBuilder.durable(DLQ).build();
    }

    @Bean
    public Queue submissionStatusQueue() {
        return QueueBuilder.durable(SUBMISSION_STATUS_QUEUE).build();
    }

    @Bean
    public Binding binding(Queue queue, DirectExchange exchange) {
        return BindingBuilder
            .bind(queue)
            .to(exchange)
            .with(ROUTING_KEY);
    }
    @Bean
    public Binding dlqBinding(Queue dlq, DirectExchange dlxExchange) {
        return BindingBuilder.bind(dlq).to(dlxExchange).with(DLQ_ROUTING_KEY);
    }

    @Bean
    public Binding submissionStatusBinding(Queue submissionStatusQueue, DirectExchange submissionStatusExchange) {
        return BindingBuilder.bind(submissionStatusQueue).to(submissionStatusExchange).with(SUBMISSION_STATUS_KEY);
    }

    @Bean
    public DirectExchange submissionResultExchange() {
        return new DirectExchange(SUBMISSION_RESULT_EXCHANGE);
    }

    @Bean
    public Queue submissionResultQueue() {
        return QueueBuilder.durable(SUBMISSION_RESULT_QUEUE).build();
    }

    @Bean
    public Binding submissionResultBinding(Queue submissionResultQueue, DirectExchange submissionResultExchange) {
        return BindingBuilder.bind(submissionResultQueue).to(submissionResultExchange).with(SUBMISSION_RESULT_KEY);
    }

     @Bean
    public Queue queue() {
        return QueueBuilder.durable(QUEUE)
            .withArgument("x-dead-letter-exchange", DLX_EXCHANGE)
            .withArgument("x-dead-letter-routing-key", DLQ_ROUTING_KEY)
            .build();
    }

    @Bean
    public MessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }


}
