package backend.repository;

import backend.entity.Address;
import org.springframework.data.jpa.repository.JpaRepository;

import java.math.BigInteger;

public interface AddressRepository extends JpaRepository<Address, BigInteger> {
}
