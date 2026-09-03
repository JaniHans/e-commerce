package backend.exception;


import java.util.LinkedHashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
@Slf4j
@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Validation failed");
        problemDetail.setTitle("Validation failed");
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            errors.put(error.getField(), error.getDefaultMessage());
        }
        problemDetail.setProperty("errors", errors);
        return problemDetail;
    }

    @ExceptionHandler(DuplicateException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ProblemDetail requestHandlingNoHandlerFound(DuplicateException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getLocalizedMessage());
        }
    @ExceptionHandler(RefreshTokenExpiredException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ProblemDetail refreshTokenExpired(RefreshTokenExpiredException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getLocalizedMessage());
    }

    @ExceptionHandler(PasswordResetException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ProblemDetail passwordResetFailed(PasswordResetException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getLocalizedMessage());
    }

    @ExceptionHandler(CaptchaVerificationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ProblemDetail captchaVerificationFailed(CaptchaVerificationException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getLocalizedMessage());
        problemDetail.setTitle("CAPTCHA verification failed");
        return problemDetail;
    }

    @ExceptionHandler(TwoFactorRateLimitExceededException.class)
    @ResponseStatus(HttpStatus.TOO_MANY_REQUESTS)
    public ProblemDetail twoFactorRateLimitExceeded(TwoFactorRateLimitExceededException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, ex.getLocalizedMessage());
        problemDetail.setTitle("Too many two-factor verification attempts");
        return problemDetail;
    }

    @ExceptionHandler(RateLimitExceededException.class)
    @ResponseStatus(HttpStatus.TOO_MANY_REQUESTS)
    public ProblemDetail rateLimitExceeded(RateLimitExceededException ex, HttpServletResponse response) {
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(ex.getRetryAfterSeconds()));
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(
                HttpStatus.TOO_MANY_REQUESTS, ex.getLocalizedMessage());
        problemDetail.setTitle("Too many requests");
        problemDetail.setProperty("retryAfter", ex.getRetryAfterSeconds());
        return problemDetail;
    }

    @ExceptionHandler(TwoFactorChallengeException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ProblemDetail twoFactorChallengeFailed(TwoFactorChallengeException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getLocalizedMessage());
        problemDetail.setTitle("Two-factor verification failed");
        return problemDetail;
    }

    @ExceptionHandler(TwoFactorException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ProblemDetail twoFactorFailed(TwoFactorException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getLocalizedMessage());
        problemDetail.setTitle("Two-factor authentication failed");
        return problemDetail;
    }

    @ExceptionHandler(AuthenticationException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ProblemDetail invalidAuthorization(AuthenticationException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Unauthorized access");
    }
    @ExceptionHandler(BadCredentialsException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ProblemDetail invalidCredentials(BadCredentialsException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Invalid credentials");
    }
    @ExceptionHandler(AuthorizationDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ProblemDetail authorizationDenied(AuthorizationDeniedException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getLocalizedMessage());
    }

    @ExceptionHandler(AdminTwoFactorRequiredException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ProblemDetail adminTwoFactorRequired(AdminTwoFactorRequiredException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getLocalizedMessage());
        problemDetail.setTitle("Admin two-factor enrollment required");
        problemDetail.setProperty("code", AdminTwoFactorRequiredException.CODE);
        return problemDetail;
    }

    @ExceptionHandler(LastAdminRemovalException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ProblemDetail lastAdminRemoval(LastAdminRemovalException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getLocalizedMessage());
        problemDetail.setTitle("Last admin cannot be removed");
        problemDetail.setProperty("code", LastAdminRemovalException.CODE);
        return problemDetail;
    }

    @ExceptionHandler(CategoryInUseException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ProblemDetail categoryInUse(CategoryInUseException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getLocalizedMessage());
        problemDetail.setTitle("Category in use");
        problemDetail.setProperty("code", CategoryInUseException.CODE);
        return problemDetail;
    }

    @ExceptionHandler(InsufficientStockException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ProblemDetail insufficientStock(InsufficientStockException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getLocalizedMessage());
        problemDetail.setTitle("Insufficient stock");
        return problemDetail;
    }

    @ExceptionHandler(OrderNotCancellableException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ProblemDetail orderNotCancellable(OrderNotCancellableException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getLocalizedMessage());
        problemDetail.setTitle("Order not cancellable");
        problemDetail.setProperty("code", OrderNotCancellableException.CODE);
        return problemDetail;
    }

    @ExceptionHandler(OrderNotRefundableException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ProblemDetail orderNotRefundable(OrderNotRefundableException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getLocalizedMessage());
        problemDetail.setTitle("Order not refundable");
        problemDetail.setProperty("code", OrderNotRefundableException.CODE);
        return problemDetail;
    }

    @ExceptionHandler(OrderStatusConflictException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ProblemDetail orderStatusConflict(OrderStatusConflictException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getLocalizedMessage());
        problemDetail.setTitle("Order status conflict");
        problemDetail.setProperty("code", OrderStatusConflictException.CODE);
        return problemDetail;
    }

    @ExceptionHandler(ReviewNotPurchasedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ProblemDetail reviewNotPurchased(ReviewNotPurchasedException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getLocalizedMessage());
        problemDetail.setTitle("Purchase required to review");
        problemDetail.setProperty("code", ReviewNotPurchasedException.CODE);
        return problemDetail;
    }

    @ExceptionHandler(EmptyCartException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ProblemDetail emptyCart(EmptyCartException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getLocalizedMessage());
        problemDetail.setTitle("Cart is empty");
        return problemDetail;
    }

    @ExceptionHandler(AddressValidationRejectedException.class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
    public ProblemDetail addressRejected(AddressValidationRejectedException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNPROCESSABLE_ENTITY, ex.getLocalizedMessage());
        problemDetail.setTitle("Address validation failed");
        problemDetail.setProperty("errors", ex.getErrors());
        return problemDetail;
    }

    @ExceptionHandler(AddressValidationUnavailableException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public ProblemDetail addressUnavailable(AddressValidationUnavailableException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE, "Address validation service unavailable");
        problemDetail.setTitle("Address validation unavailable");
        return problemDetail;
    }

    @ExceptionHandler(UnsupportedPaymentMethodException.class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
    public ProblemDetail unsupportedPaymentMethod(UnsupportedPaymentMethodException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNPROCESSABLE_ENTITY, ex.getLocalizedMessage());
        problemDetail.setTitle("Payment method not supported");
        return problemDetail;
    }

    @ExceptionHandler(PaymentAuthorizationFailedException.class)
    @ResponseStatus(HttpStatus.PAYMENT_REQUIRED)
    public ProblemDetail paymentAuthorizationFailed(PaymentAuthorizationFailedException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(
                HttpStatus.PAYMENT_REQUIRED, ex.getLocalizedMessage());
        problemDetail.setTitle("Payment required");
        problemDetail.setProperty("code", ex.getCode());
        return problemDetail;
    }

    @ExceptionHandler(PaymentProviderUnavailableException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public ProblemDetail paymentProviderUnavailable(PaymentProviderUnavailableException ex) {
        log.error("Payment provider unavailable [code={}]", ex.getCode(), ex);
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE, ex.getLocalizedMessage());
        problemDetail.setTitle("Payment service unavailable");
        problemDetail.setProperty("code", ex.getCode());
        return problemDetail;
    }

    @ExceptionHandler(InvalidStripeWebhookException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ProblemDetail invalidStripeWebhook(InvalidStripeWebhookException ex) {
        log.warn("Stripe webhook rejected: {}", ex.getLocalizedMessage());
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Invalid webhook signature");
        problemDetail.setTitle("Invalid webhook signature");
        return problemDetail;
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ProblemDetail resourceNotFound(ResourceNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getLocalizedMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ProblemDetail malformedRequestBody(HttpMessageNotReadableException ex) {
        log.warn("Malformed request body");
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Malformed request body");
        problemDetail.setTitle("Malformed request body");
        return problemDetail;
    }

    @ExceptionHandler({InvalidImageException.class, IllegalArgumentException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ProblemDetail badRequest(RuntimeException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getLocalizedMessage());
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ProblemDetail unhandled(Exception ex) {
        log.error("Unhandled runtime error", ex);
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred");
        problemDetail.setTitle("Internal server error");
        return problemDetail;
    }
}
