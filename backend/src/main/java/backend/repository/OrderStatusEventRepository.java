package backend.repository;

import backend.entity.OrderStatusEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.math.BigInteger;
import java.util.Collection;
import java.util.List;

public interface OrderStatusEventRepository extends JpaRepository<OrderStatusEvent, BigInteger> {

    List<OrderStatusEvent> findByOrder_IdOrderByOccurredAtAscIdAsc(BigInteger orderId);

    List<OrderStatusEvent> findByOrder_IdInOrderByOccurredAtAscIdAsc(Collection<BigInteger> orderIds);
}
