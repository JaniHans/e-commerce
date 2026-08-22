package backend.repository;

import backend.entity.Order;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

/**
 * Admin list fetch that cannot reuse {@link OrderRepository#findAll} because that
 * method already binds the customer-facing entity graph.
 */
public interface OrderRepositoryCustom {

    /**
     * Pages orders with the admin graph ({@code customerDetails} included).
     *
     * @param spec     composed filters and {@link OrderRepository#unprocessedFirst()}
     * @param pageable unsorted page request so Criteria {@code orderBy} is not overwritten
     * @return page of orders
     */
    Page<Order> findAllWithAdminGraph(Specification<Order> spec, Pageable pageable);
}
