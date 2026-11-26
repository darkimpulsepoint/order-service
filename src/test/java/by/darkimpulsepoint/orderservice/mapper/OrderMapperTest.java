package by.darkimpulsepoint.orderservice.mapper;

import by.darkimpulsepoint.orderservice.dto.CreateOrderRequest;
import by.darkimpulsepoint.orderservice.dto.OrderDto;
import by.darkimpulsepoint.orderservice.dto.OrderItemDto;
import by.darkimpulsepoint.orderservice.dto.OrderItemRequest;
import by.darkimpulsepoint.orderservice.entity.Item;
import by.darkimpulsepoint.orderservice.entity.Order;
import by.darkimpulsepoint.orderservice.entity.OrderItem;
import by.darkimpulsepoint.orderservice.entity.OrderStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class OrderMapperTest {

    private final OrderMapper mapper = new OrderMapperImpl();

    @Test
    void toEntity_fromCreateRequest_setsUserAndDefaults() {
        CreateOrderRequest request = new CreateOrderRequest("ivan@mail.com", List.of(new OrderItemRequest(1L, 2)));

        Order order = mapper.toEntity(request, 7L);

        assertThat(order.getId()).isNull();
        assertThat(order.getUserId()).isEqualTo(7L);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.NEW);
        assertThat(order.getTotalPrice()).isEqualByComparingTo("0");
        assertThat(order.isDeleted()).isFalse();
        assertThat(order.getItems()).isEmpty();
    }

    @Test
    void toEntity_fromOrderItemDto_keepsItemReferenceAndQuantity() {
        OrderItemDto dto = new OrderItemDto(5L, 1L, "Phone", new BigDecimal("10.00"), 3);

        OrderItem line = mapper.toEntity(dto);

        assertThat(line.getId()).isNull();
        assertThat(line.getOrder()).isNull();
        assertThat(line.getItem().getId()).isEqualTo(1L);
        assertThat(line.getQuantity()).isEqualTo(3);
    }

    @Test
    void toDto_mapsOrderWithLines() {
        Item phone = new Item();
        phone.setId(1L);
        phone.setName("Phone");
        phone.setPrice(new BigDecimal("10.00"));
        Order order = mapper.toEntity(new CreateOrderRequest("ivan@mail.com", List.of()), 7L);
        order.setItemQuantities(Map.of(phone, 2));

        OrderDto dto = mapper.toDto(order);

        assertThat(dto.userId()).isEqualTo(7L);
        assertThat(dto.totalPrice()).isEqualByComparingTo("20.00");
        assertThat(dto.items()).singleElement().satisfies(line -> {
            assertThat(line.itemId()).isEqualTo(1L);
            assertThat(line.itemName()).isEqualTo("Phone");
            assertThat(line.quantity()).isEqualTo(2);
        });
    }
}
