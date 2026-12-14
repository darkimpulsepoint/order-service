package by.darkimpulsepoint.orderservice.event;

import java.math.BigDecimal;

public record PaymentEvent(String paymentId, Long orderId, PaymentStatus status, BigDecimal paymentAmount) {

    public enum PaymentStatus {
        SUCCESS,
        FAILED
    }
}
