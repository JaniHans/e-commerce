package backend.repository;

import backend.entity.DeliveryOption;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DeliveryOptionRepository extends JpaRepository<DeliveryOption, Long> {

    List<DeliveryOption> findByActiveTrueOrderByAmountAsc();

    List<DeliveryOption> findAllByOrderByAmountAsc();

    Optional<DeliveryOption> findByCodeIgnoreCase(String code);

    Optional<DeliveryOption> findByCodeIgnoreCaseAndActiveTrue(String code);

    boolean existsByCodeIgnoreCase(String code);
}
