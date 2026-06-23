package backend.validation;

import static org.assertj.core.api.Assertions.assertThat;

import backend.dto.login.user.LoginRequest;
import backend.dto.login.user.ForgotPasswordRequest;
import backend.dto.login.user.ResetPasswordRequest;
import backend.dto.login.user.SignUpRequest;
import backend.entity.Product;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.math.BigDecimal;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class RequestValidationTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        validatorFactory.close();
    }

    @Test
    void loginRejectsBlankAndOutOfRangeIdentifier() {
        assertThat(violatedProperties(new LoginRequest("", "ValidPassword123!", null)))
                .contains("userNameOrEmail");
        assertThat(violatedProperties(new LoginRequest("ab", "ValidPassword123!", null)))
                .contains("userNameOrEmail");
        assertThat(violatedProperties(new LoginRequest("a".repeat(65), "ValidPassword123!", null)))
                .contains("userNameOrEmail");
    }

    @Test
    void loginRejectsBlankPassword() {
        assertThat(violatedProperties(new LoginRequest("shopper@example.test", "", null)))
                .contains("password");
    }

    @Test
    void registerRejectsInvalidEmailAndEmptyPassword() {
        assertThat(violatedProperties(new SignUpRequest("not-an-email", "ValidPassword123!", null)))
                .contains("email");
        assertThat(violatedProperties(new SignUpRequest("a@b.c", "ValidPassword123!", null)))
                .contains("email");
        assertThat(violatedProperties(new SignUpRequest("shopper@example.test", "", null)))
                .contains("password");
    }

    @Test
    void forgotPasswordRejectsInvalidEmail() {
        assertThat(violatedProperties(new ForgotPasswordRequest("", null)))
                .contains("email");
        assertThat(violatedProperties(new ForgotPasswordRequest("not-an-email", null)))
                .contains("email");
    }

    @Test
    void resetPasswordRejectsBlankTokenAndInvalidPasswordLength() {
        assertThat(violatedProperties(new ResetPasswordRequest("", "ValidPassword123!")))
                .contains("token");
        assertThat(violatedProperties(new ResetPasswordRequest("token", "1234")))
                .contains("newPassword");
        assertThat(violatedProperties(new ResetPasswordRequest("token", "a".repeat(65))))
                .contains("newPassword");
    }

    @Test
    void productRejectsMissingRequiredNamePriceAndBrand() {
        Product product = new Product();

        assertThat(violatedProperties(product))
                .contains("name", "price", "brand");
    }

    @Test
    void productStockQuantityCurrentlyHasNoMissingValueViolationBecauseItIsPrimitive() {
        Product product = new Product();
        product.setName("Running shoe");
        product.setPrice(BigDecimal.TEN);
        product.setBrand("Example Brand");

        assertThat(violatedProperties(product)).doesNotContain("stockQuantity");
    }

    private static Set<String> violatedProperties(Object value) {
        return validator.validate(value).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(java.util.stream.Collectors.toSet());
    }
}
