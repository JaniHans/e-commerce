package backend.repository;

import backend.entity.Order;
import jakarta.persistence.EntityGraph;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

/**
 * Criteria implementation so {@link OrderRepository#unprocessedFirst()} can set {@code orderBy}.
 * A named Spring Data finder cannot carry a second {@code @EntityGraph} and still honor that sort.
 */
public class OrderRepositoryImpl implements OrderRepositoryCustom {

    private static final String FETCH_GRAPH = "jakarta.persistence.fetchgraph";

    private final EntityManager entityManager;

    public OrderRepositoryImpl(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public Page<Order> findAllWithAdminGraph(Specification<Order> spec, Pageable pageable) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        TypedQuery<Order> typedQuery = entityManager.createQuery(selectQuery(cb, spec));
        typedQuery.setHint(FETCH_GRAPH, adminGraph());
        if (pageable.isPaged()) {
            typedQuery.setFirstResult((int) pageable.getOffset());
            typedQuery.setMaxResults(pageable.getPageSize());
        }
        long total = entityManager.createQuery(countQuery(cb, spec)).getSingleResult();
        return new PageImpl<>(typedQuery.getResultList(), pageable, total);
    }

    private CriteriaQuery<Order> selectQuery(CriteriaBuilder cb, Specification<Order> spec) {
        CriteriaQuery<Order> query = cb.createQuery(Order.class);
        Root<Order> root = query.from(Order.class);
        query.select(root);
        Predicate predicate = spec.toPredicate(root, query, cb);
        if (predicate != null) {
            query.where(predicate);
        }
        return query;
    }

    private CriteriaQuery<Long> countQuery(CriteriaBuilder cb, Specification<Order> spec) {
        CriteriaQuery<Long> query = cb.createQuery(Long.class);
        Root<Order> root = query.from(Order.class);
        query.select(cb.count(root));
        Predicate predicate = spec.toPredicate(root, query, cb);
        if (predicate != null) {
            query.where(predicate);
        }
        return query;
    }

    private EntityGraph<Order> adminGraph() {
        EntityGraph<Order> graph = entityManager.createEntityGraph(Order.class);
        graph.addAttributeNodes("payment", "shippingAddress", "user", "customerDetails");
        graph.addSubgraph("orderItems").addAttributeNodes("product");
        return graph;
    }
}
