package backend.repository;

import backend.entity.Category;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    Optional<Category> findByName(String name);

    boolean existsByName(String name);

    boolean existsByNameAndDeletedAtIsNull(String name);

    List<Category> findByDeletedAtIsNull(Sort sort);

    Optional<Category> findByIdAndDeletedAtIsNull(Long id);

    List<Category> findByDeletedAtIsNullAndNameContainingIgnoreCase(String name, Pageable pageable);
}
