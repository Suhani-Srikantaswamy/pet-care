package com.petcare.notification.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    @Bean
    public TopicExchange bookingExchange(@Value("${petcare.messaging.exchange}") String exchange) {
        return new TopicExchange(exchange, true, false);
    }

    /** Durable queue: if notification-service is down, events wait here and are delivered later. */
    @Bean
    public Queue notificationQueue(@Value("${petcare.messaging.queue}") String queue) {
        return QueueBuilder.durable(queue).build();
    }

    @Bean
    public Binding bookingBinding(Queue notificationQueue, TopicExchange bookingExchange) {
        return BindingBuilder.bind(notificationQueue).to(bookingExchange).with("booking.#");
    }

    @Bean
    public MessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter(objectMapper);
        // ignore the producer's __TypeId__ header and use the listener's parameter type
        converter.setAlwaysConvertToInferredType(true);
        return converter;
    }
}
