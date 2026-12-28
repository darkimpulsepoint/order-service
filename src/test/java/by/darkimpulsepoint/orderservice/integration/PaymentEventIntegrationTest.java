package by.darkimpulsepoint.orderservice.integration;

import by.darkimpulsepoint.orderservice.dto.CreateOrderRequest;
import by.darkimpulsepoint.orderservice.dto.OrderItemRequest;
import by.darkimpulsepoint.orderservice.dto.OrderResponse;
import by.darkimpulsepoint.orderservice.entity.OrderStatus;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

class PaymentEventIntegrationTest extends AbstractIntegrationTest {

    private static final String TOPIC = "create-payment";
    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    private Long orderId;

    @BeforeEach
    void createOrder() {
        Long itemId = createItem("Phone", "10.00");
        stubUser(7L, "ivan@mail.com");
        orderId = admin.post().uri("/api/v1/orders")
                .body(new CreateOrderRequest("ivan@mail.com", List.of(new OrderItemRequest(itemId, 2))))
                .retrieve().body(OrderResponse.class).order().id();
    }

    @Test
    void successfulPayment_movesOrderToProcessing() {
        send(event("SUCCESS", "20.00"));

        awaitStatus(OrderStatus.PROCESSING);
    }

    @Test
    void failedPayment_canBeFollowedBySuccessfulOne() {
        send(event("FAILED", "20.00"));
        awaitStatus(OrderStatus.PAYMENT_FAILED);

        send(event("SUCCESS", "20.00"));
        awaitStatus(OrderStatus.PROCESSING);
    }

    @Test
    void malformedEvent_goesToDeadLetterTopicAndDoesNotBlockNextOnes() {
        String malformed = "not-json-" + UUID.randomUUID();
        send(malformed);
        send(event("SUCCESS", "20.00"));

        awaitStatus(OrderStatus.PROCESSING);
        assertThat(readDeadLetters(malformed)).isTrue();
    }

    private void send(String value) {
        kafkaTemplate.send(TOPIC, orderId.toString(), value).join();
    }

    private String event(String status, String amount) {
        return """
                {"eventType": "CREATE_PAYMENT", "paymentId": "p-1", "orderId": %d, "userId": 7, "status": "%s",
                 "paymentAmount": %s, "timestamp": "2026-12-13T10:00:00Z"}
                """.formatted(orderId, status, amount);
    }

    private void awaitStatus(OrderStatus status) {
        await().atMost(TIMEOUT).untilAsserted(() ->
                assertThat(orderRepository.findById(orderId).orElseThrow().getStatus()).isEqualTo(status));
    }

    private static boolean readDeadLetters(String expected) {
        Map<String, Object> config = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, UUID.randomUUID().toString(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        try (Consumer<String, String> consumer =
                     new KafkaConsumer<>(config, new StringDeserializer(), new StringDeserializer())) {
            consumer.subscribe(List.of(TOPIC + "-dlt"));
            List<String> values = new ArrayList<>();
            await().atMost(TIMEOUT).until(() -> {
                for (ConsumerRecord<String, String> deadLetter : consumer.poll(Duration.ofMillis(500))) {
                    values.add(deadLetter.value());
                }
                return values.contains(expected);
            });
            return true;
        }
    }
}
