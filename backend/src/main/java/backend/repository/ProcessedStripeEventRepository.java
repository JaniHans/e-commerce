package backend.repository;

import backend.entity.ProcessedStripeEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.math.BigInteger;
import java.util.Optional;

public interface ProcessedStripeEventRepository extends JpaRepository<ProcessedStripeEvent, BigInteger> {

    Optional<ProcessedStripeEvent> findByEventId(String eventId);
}
