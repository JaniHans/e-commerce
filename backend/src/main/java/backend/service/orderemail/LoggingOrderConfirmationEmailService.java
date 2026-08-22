package backend.service.orderemail;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.math.BigInteger;

/**
 * Dev/test stand-in: logs the confirmation instead of sending SMTP.
 */
@Slf4j
@Service
@Profile("!prod")
public class LoggingOrderConfirmationEmailService implements OrderConfirmationEmailService {

    @Override
    public void sendOrderConfirmation(String email, BigInteger orderId) {
        log.info("Local order confirmation for to={} orderId={}", maskEmail(email), orderId);
    }

    @Override
    public void sendPaymentFailed(String email, BigInteger orderId) {
        log.info("Local payment-failed email for to={} orderId={}", maskEmail(email), orderId);
    }

    @Override
    public void sendRefundConfirmation(String email, BigInteger orderId) {
        log.info("Local refund confirmation email for to={} orderId={}", maskEmail(email), orderId);
    }

    private static String maskEmail(String email) {
        if (email == null || email.isBlank()) {
            return "<none>";
        }
        int atIndex = email.indexOf('@');
        if (atIndex <= 1) {
            return "***" + (atIndex >= 0 ? email.substring(atIndex) : "");
        }
        return email.charAt(0) + "***" + email.substring(atIndex);
    }
}
