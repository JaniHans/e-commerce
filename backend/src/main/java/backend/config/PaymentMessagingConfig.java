package backend.config;

import backend.messaging.NoOpOrderStatusPublisher;
import backend.messaging.NoOpPaymentStatusPublisher;
import backend.messaging.OrderStatusPublisher;
import backend.messaging.PaymentStatusPublisher;
import backend.messaging.RabbitOrderStatusPublisher;
import backend.messaging.RabbitPaymentStatusPublisher;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.boot.amqp.autoconfigure.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ topology for payment and order status, plus no-op publishers when disabled.
 */
@Configuration
@EnableConfigurationProperties(PaymentQueueProperties.class)
public class PaymentMessagingConfig {

    @Bean
    @ConditionalOnProperty(prefix = "app.payments.queue", name = "enabled", havingValue = "false", matchIfMissing = true)
    public PaymentStatusPublisher noOpPaymentStatusPublisher() {
        return new NoOpPaymentStatusPublisher();
    }

    @Bean
    @ConditionalOnProperty(prefix = "app.payments.queue", name = "enabled", havingValue = "false", matchIfMissing = true)
    public OrderStatusPublisher noOpOrderStatusPublisher() {
        return new NoOpOrderStatusPublisher();
    }

    @Configuration
    @EnableRabbit
    @ConditionalOnProperty(prefix = "app.payments.queue", name = "enabled", havingValue = "true")
    static class RabbitEnabledConfig {

        @Bean
        DirectExchange paymentsExchange(PaymentQueueProperties properties) {
            return new DirectExchange(properties.getExchange(), true, false);
        }

        @Bean
        Queue paymentStatusQueue(PaymentQueueProperties properties) {
            return QueueBuilder.durable(properties.getQueueName())
                    .withArgument("x-dead-letter-exchange", "")
                    .withArgument("x-dead-letter-routing-key", properties.getDlq())
                    .build();
        }

        @Bean
        Queue paymentStatusDlq(PaymentQueueProperties properties) {
            return QueueBuilder.durable(properties.getDlq()).build();
        }

        @Bean
        Queue orderStatusQueue(PaymentQueueProperties properties) {
            return QueueBuilder.durable(properties.getOrderQueueName())
                    .withArgument("x-dead-letter-exchange", "")
                    .withArgument("x-dead-letter-routing-key", properties.getOrderDlq())
                    .build();
        }

        @Bean
        Queue orderStatusDlq(PaymentQueueProperties properties) {
            return QueueBuilder.durable(properties.getOrderDlq()).build();
        }

        @Bean
        Binding paymentStatusBinding(
                Queue paymentStatusQueue,
                DirectExchange paymentsExchange,
                PaymentQueueProperties properties) {
            return BindingBuilder.bind(paymentStatusQueue).to(paymentsExchange).with(properties.getRoutingKey());
        }

        @Bean
        Binding orderStatusBinding(
                Queue orderStatusQueue,
                DirectExchange paymentsExchange,
                PaymentQueueProperties properties) {
            return BindingBuilder.bind(orderStatusQueue).to(paymentsExchange).with(properties.getOrderRoutingKey());
        }

        @Bean
        JacksonJsonMessageConverter paymentStatusMessageConverter() {
            return new JacksonJsonMessageConverter("backend.messaging");
        }

        @Bean
        RabbitTemplate rabbitTemplate(
                ConnectionFactory connectionFactory,
                JacksonJsonMessageConverter paymentStatusMessageConverter) {
            RabbitTemplate rabbitTemplate = new RabbitTemplate(connectionFactory);
            rabbitTemplate.setMessageConverter(paymentStatusMessageConverter);
            return rabbitTemplate;
        }

        @Bean
        SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
                ConnectionFactory connectionFactory,
                JacksonJsonMessageConverter paymentStatusMessageConverter,
                SimpleRabbitListenerContainerFactoryConfigurer configurer) {
            SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
            configurer.configure(factory, connectionFactory);
            factory.setMessageConverter(paymentStatusMessageConverter);
            factory.setDefaultRequeueRejected(false);
            return factory;
        }

        @Bean
        PaymentStatusPublisher rabbitPaymentStatusPublisher(
                RabbitTemplate rabbitTemplate,
                PaymentQueueProperties properties) {
            return new RabbitPaymentStatusPublisher(rabbitTemplate, properties);
        }

        @Bean
        OrderStatusPublisher rabbitOrderStatusPublisher(
                RabbitTemplate rabbitTemplate,
                PaymentQueueProperties properties) {
            return new RabbitOrderStatusPublisher(rabbitTemplate, properties);
        }
    }
}
