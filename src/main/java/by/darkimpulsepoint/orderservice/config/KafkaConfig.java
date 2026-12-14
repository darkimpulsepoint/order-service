package by.darkimpulsepoint.orderservice.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.converter.RecordMessageConverter;
import org.springframework.kafka.support.converter.StringJacksonJsonMessageConverter;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class KafkaConfig {

    private static final int PARTITIONS = 3;
    private static final long RETRY_INTERVAL_MS = 1000;
    private static final long MAX_RETRIES = 3;

    @Bean
    public RecordMessageConverter recordMessageConverter() {
        return new StringJacksonJsonMessageConverter();
    }

    @Bean
    public DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate) {
        return new DefaultErrorHandler(new DeadLetterPublishingRecoverer(kafkaTemplate),
                new FixedBackOff(RETRY_INTERVAL_MS, MAX_RETRIES));
    }

    @Bean
    public KafkaAdmin.NewTopics paymentTopics(@Value("${kafka.topics.create-payment}") String topic) {
        NewTopic main = TopicBuilder.name(topic).partitions(PARTITIONS).build();
        NewTopic deadLetters = TopicBuilder.name(topic + "-dlt").partitions(PARTITIONS).build();
        return new KafkaAdmin.NewTopics(main, deadLetters);
    }
}
