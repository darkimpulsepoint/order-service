package by.darkimpulsepoint.orderservice.event;

import by.darkimpulsepoint.orderservice.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PaymentEventListener {

    private final OrderService orderService;

    @KafkaListener(topics = "${kafka.topics.create-payment}")
    public void onCreatePayment(PaymentEvent event) {
        orderService.applyPayment(event);
    }
}
