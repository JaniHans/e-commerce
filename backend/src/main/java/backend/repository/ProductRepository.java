package backend.repository;

import backend.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.math.BigInteger;

public interface ProductRepository extends JpaRepository<Product, BigInteger>, JpaSpecificationExecutor<Product> {

    boolean existsByDeletedAtIsNull();
}
