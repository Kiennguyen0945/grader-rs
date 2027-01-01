package com.example.demo.rabbitmq;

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
     public DirectExchange submissionStatusExchange() {
         return new DirectExchange(SUBMISSION_STATUS_EXCHANGE);
     }

     
	 @Bean
	    public Queue submissionStatusQueue() {
	        return QueueBuilder.durable(SUBMISSION_STATUS_QUEUE).build();
	    }

    @Bean
    public Binding submissionStatusBinding(Queue submissionStatusQueue, DirectExchange
    submissionStatusExchange) {
        return BindingBuilder
            .bind(submissionStatusQueue)
            .to(submissionStatusExchange)
            .with(SUBMISSION_STATUS_KEY);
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
        return BindingBuilder
            .bind(submissionResultQueue)
            .to(submissionResultExchange)
            .with(SUBMISSION_RESULT_KEY);
    }



    @Bean
    public MessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }

}
