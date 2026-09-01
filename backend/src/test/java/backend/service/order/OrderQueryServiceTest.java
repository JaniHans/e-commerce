package backend.service.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.dto.checkout.OrderResponse;
import backend.dto.order.OrderListResponse;
import backend.entity.Order;
import backend.entity.User;
import backend.enums.OrderSort;
import backend.exception.ResourceNotFoundException;
import backend.repository.OrderRepository;
import backend.repository.OrderStatusEventRepository;
import backend.service.checkout.CheckoutOrderFactory;
import backend.service.delivery.DeliveryOptionService;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
class OrderQueryServiceTest {

    private static final UUID OWNER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final Instant CREATED = Instant.parse("2026-08-16T12:00:00Z");
    private static final Instant UPDATED = Instant.parse("2026-08-16T12:10:00Z");

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private OrderStatusEventRepository orderStatusEventRepository;
    @Mock
    private DeliveryOptionService deliveryOptionService;

    private OrderQueryService orderQueryService;

    @BeforeEach
    void setUp() {
        orderQueryService = new OrderQueryService(orderRepository, orderStatusEventRepository, deliveryOptionService);
    }

    @Test
    void listFiltersByStatusForCurrentUser() {
        Order order = ownedOrder(CheckoutOrderFactory.ORDER_PAID);
        when(orderRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(order), PageRequest.of(0, 20), 1));
        when(orderStatusEventRepository.findByOrder_IdInOrderByOccurredAtAscIdAsc(any()))
                .thenReturn(List.of());

        OrderListResponse response = orderQueryService.list(
                OWNER_ID, "paid", OrderSort.DATE_DESC, null, null, 0, 20);

        assertThat(response.items()).hasSize(1);
        assertThat(response.totalItems()).isEqualTo(1);
        verify(orderRepository).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    void listDefaultsToDateDescendingAndClampsSize() {
        when(orderRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 50), 0));

        orderQueryService.list(OWNER_ID, null, null, null, null, 0, 200);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(orderRepository).findAll(any(Specification.class), captor.capture());
        Pageable pageable = captor.getValue();
        assertThat(pageable.getPageSize()).isEqualTo(50);
        assertThat(pageable.getSort()).isEqualTo(Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    @Test
    void pendingTimelineHasSingleEntryAndIsCancellable() {
        Order order = ownedOrder(CheckoutOrderFactory.ORDER_PENDING);
        when(orderRepository.findWithDetailGraphById(BigInteger.TEN)).thenReturn(Optional.of(order));
        when(orderStatusEventRepository.findByOrder_IdOrderByOccurredAtAscIdAsc(BigInteger.TEN))
                .thenReturn(List.of());

        OrderResponse response = orderQueryService.get(OWNER_ID, BigInteger.TEN);

        assertThat(response.cancellable()).isTrue();
        assertThat(response.statusUpdates()).hasSize(1);
        assertThat(response.statusUpdates().getFirst().status()).isEqualTo("pending");
        assertThat(response.paymentClientSecret()).isNull();
    }

    @Test
    void paidTimelineAddsCurrentStatusWhenUpdatedAtDiffers() {
        Order order = ownedOrder(CheckoutOrderFactory.ORDER_PAID);
        when(orderRepository.findWithDetailGraphById(BigInteger.TEN)).thenReturn(Optional.of(order));
        when(orderStatusEventRepository.findByOrder_IdOrderByOccurredAtAscIdAsc(BigInteger.TEN))
                .thenReturn(List.of());

        OrderResponse response = orderQueryService.get(OWNER_ID, BigInteger.TEN);

        assertThat(response.cancellable()).isTrue();
        assertThat(response.statusUpdates()).hasSize(2);
        assertThat(response.statusUpdates().get(1).status()).isEqualTo("paid");
        assertThat(response.statusUpdates().get(1).occurredAt()).isEqualTo(UPDATED);
    }

    @Test
    void getRejectsForeignAndGuestOrders() {
        Order foreign = ownedOrder(CheckoutOrderFactory.ORDER_PENDING);
        User other = new User();
        other.setId(UUID.fromString("22222222-2222-2222-2222-222222222222"));
        foreign.setUser(other);
        when(orderRepository.findWithDetailGraphById(BigInteger.ONE)).thenReturn(Optional.of(foreign));

        assertThatThrownBy(() -> orderQueryService.get(OWNER_ID, BigInteger.ONE))
                .isInstanceOf(ResourceNotFoundException.class);

        Order guest = ownedOrder(CheckoutOrderFactory.ORDER_PENDING);
        guest.setUser(null);
        when(orderRepository.findWithDetailGraphById(BigInteger.TWO)).thenReturn(Optional.of(guest));

        assertThatThrownBy(() -> orderQueryService.get(OWNER_ID, BigInteger.TWO))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private static Order ownedOrder(String status) {
        Order order = new Order();
        order.setId(BigInteger.TEN);
        order.setStatus(status);
        order.setCreatedAt(CREATED);
        order.setUpdatedAt(UPDATED);
        order.setShippingAmount(new BigDecimal("4.90"));
        User user = new User();
        user.setId(OWNER_ID);
        order.setUser(user);
        return order;
    }
}
