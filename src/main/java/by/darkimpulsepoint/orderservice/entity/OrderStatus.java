package by.darkimpulsepoint.orderservice.entity;

public enum OrderStatus {
    NEW,
    PAYMENT_FAILED,
    PROCESSING,
    SHIPPED,
    DELIVERED,
    CANCELLED;

    public boolean isAwaitingPayment() {
        return this == NEW || this == PAYMENT_FAILED;
    }

    public boolean isFinal() {
        return this == DELIVERED || this == CANCELLED;
    }
}
