package backend.service.address;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class AddressVerdictEvaluatorTest {

    @Test
    void acceptsCompletePremiseAddress() {
        assertThat(AddressVerdictEvaluator.fieldErrors(true, "PREMISE")).isEmpty();
        assertThat(AddressVerdictEvaluator.fieldErrors(true, "SUB_PREMISE")).isEmpty();
    }

    @Test
    void rejectsIncompleteOrCoarseAddress() {
        Map<String, String> incomplete = AddressVerdictEvaluator.fieldErrors(false, "PREMISE");
        assertThat(incomplete).containsKey("shippingAddress");

        Map<String, String> coarse = AddressVerdictEvaluator.fieldErrors(true, "ROUTE");
        assertThat(coarse).containsKey("shippingAddress.street");
    }
}
