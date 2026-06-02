package backend.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.ParameterizedType;
import java.math.BigInteger;
import org.junit.jupiter.api.Test;

class ProductRepositoryContractTest {

    @Test
    void productRepositoryUsesProductIdType() {
        ParameterizedType repositoryType = (ParameterizedType) ProductRepository.class.getGenericInterfaces()[0];

        assertThat(repositoryType.getActualTypeArguments()[1]).isEqualTo(BigInteger.class);
    }
}
