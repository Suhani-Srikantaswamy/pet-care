package com.petcare.caretaker.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** caretaker-service only listens to review events (routing key booking.reviewed). */
@Configuration
public class RabbitConfig {

    @Bean
    public TopicExchange bookingExchange(@Value("${petcare.messaging.exchange}") String exchange) {
        return new TopicExchange(exchange, true, false);
    }

    @Bean
    public Queue reviewQueue(@Value("${petcare.messaging.review-queue}") String queue) {
        return QueueBuilder.durable(queue).build();
    }

    @Bean
    public Binding reviewBinding(Queue reviewQueue, TopicExchange bookingExchange) {
        return BindingBuilder.bind(reviewQueue).to(bookingExchange).with("booking.reviewed");
    }

    @Bean
    public MessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter(objectMapper);
        converter.setAlwaysConvertToInferredType(true);
        return converter;
    }
}
