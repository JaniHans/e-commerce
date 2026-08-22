package backend.service.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.repository.OrderRepository;
import backend.repository.OrderStatusEventRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
class AdminOrderQueryServiceTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private OrderStatusEventRepository orderStatusEventRepository;

    private AdminOrderQueryService adminOrderQueryService;

    @BeforeEach
    void setUp() {
        adminOrderQueryService = new AdminOrderQueryService(orderRepository, orderStatusEventRepository);
    }

    @Test
    void listWithoutFiltersCallsAdminGraphFinder() {
        when(orderRepository.findAllWithAdminGraph(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        adminOrderQueryService.list(null, null, null, 0, 20);

        verify(orderRepository).findAllWithAdminGraph(any(Specification.class), any(Pageable.class));
    }

    @Test
    void listClampsSizeToFiftyAndLeavesPageRequestUnsorted() {
        when(orderRepository.findAllWithAdminGraph(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 50), 0));

        adminOrderQueryService.list(null, null, null, 0, 200);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(orderRepository).findAllWithAdminGraph(any(Specification.class), captor.capture());
        Pageable pageable = captor.getValue();
        assertThat(pageable.getPageSize()).isEqualTo(50);
        assertThat(pageable.getSort().isSorted()).isFalse();
    }
}
