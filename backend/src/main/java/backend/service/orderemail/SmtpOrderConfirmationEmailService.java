package backend.service.orderemail;

import backend.config.OrderConfirmationProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.math.BigInteger;

/**
 * Production SMTP delivery for order confirmation. Failure is logged and does
 * not roll back an already succeeded payment.
 */
@Slf4j
@Service
@Profile("prod")
public class SmtpOrderConfirmationEmailService implements OrderConfirmationEmailService {

    private final JavaMailSender mailSender;
    private final OrderConfirmationProperties orderConfirmationProperties;

    public SmtpOrderConfirmationEmailService(
            JavaMailSender mailSender,
            OrderConfirmationProperties orderConfirmationProperties) {
        this.mailSender = mailSender;
        this.orderConfirmationProperties = orderConfirmationProperties;
    }

    @Override
    public void sendOrderConfirmation(String email, BigInteger orderId) {
        String maskedRecipient = maskEmail(email);
        log.info(
                "Sending order confirmation email from={} subject=\"{}\" to={} orderId={}",
                orderConfirmationProperties.getEmailFrom(),
                orderConfirmationProperties.getEmailSubject(),
                maskedRecipient,
                orderId);

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(orderConfirmationProperties.getEmailFrom());
        message.setTo(email);
        message.setSubject(orderConfirmationProperties.getEmailSubject());
        message.setText("""
                Thank you for your order.

                Your payment was received. Order number: %s

                Keep this email as your receipt. Card details are never stored by this shop.
                """.formatted(orderId));

        try {
            mailSender.send(message);
            log.info("Order confirmation email handed off to SMTP for to={} orderId={}", maskedRecipient, orderId);
        } catch (MailException exception) {
            log.error("Failed to send order confirmation email to={} orderId={}", maskedRecipient, orderId, exception);
        }
    }

    @Override
    public void sendPaymentFailed(String email, BigInteger orderId) {
        String maskedRecipient = maskEmail(email);
        log.info(
                "Sending payment-failed email from={} subject=\"{}\" to={} orderId={}",
                orderConfirmationProperties.getEmailFrom(),
                orderConfirmationProperties.getPaymentFailedEmailSubject(),
                maskedRecipient,
                orderId);

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(orderConfirmationProperties.getEmailFrom());
        message.setTo(email);
        message.setSubject(orderConfirmationProperties.getPaymentFailedEmailSubject());
        message.setText("""
                We could not complete payment for your order.

                Order number: %s

                Stock held for this order has been released. Card details are never stored by this shop.
                """.formatted(orderId));

        try {
            mailSender.send(message);
            log.info("Payment-failed email handed off to SMTP for to={} orderId={}", maskedRecipient, orderId);
        } catch (MailException exception) {
            log.error("Failed to send payment-failed email to={} orderId={}", maskedRecipient, orderId, exception);
        }
    }

    @Override
    public void sendRefundConfirmation(String email, BigInteger orderId) {
        String maskedRecipient = maskEmail(email);
        log.info(
                "Sending refund confirmation email from={} subject=\"{}\" to={} orderId={}",
                orderConfirmationProperties.getEmailFrom(),
                orderConfirmationProperties.getRefundEmailSubject(),
                maskedRecipient,
                orderId);

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(orderConfirmationProperties.getEmailFrom());
        message.setTo(email);
        message.setSubject(orderConfirmationProperties.getRefundEmailSubject());
        message.setText("""
                Your refund has been processed.

                Order number: %s

                The payment for this order was returned. Card details are never stored by this shop.
                """.formatted(orderId));

        try {
            mailSender.send(message);
            log.info("Refund confirmation email handed off to SMTP for to={} orderId={}", maskedRecipient, orderId);
        } catch (MailException exception) {
            log.error("Failed to send refund confirmation email to={} orderId={}", maskedRecipient, orderId, exception);
        }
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
