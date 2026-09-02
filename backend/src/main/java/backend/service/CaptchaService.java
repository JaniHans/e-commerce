package backend.service;

import backend.config.CaptchaProperties;
import backend.exception.CaptchaVerificationException;
import backend.security.captcha.CaptchaVerificationResult;
import backend.security.captcha.CaptchaVerifier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class CaptchaService {

    private static final String REGISTRATION_ACTION = "register";
    private static final String FORGOT_PASSWORD_ACTION = "forgot_password";
    private static final String CONTACT_ACTION = "contact";

    private final CaptchaProperties captchaProperties;
    private final CaptchaVerifier captchaVerifier;

    public void verifyRegistration(String token, String remoteIp) {
        verifyRequired(token, REGISTRATION_ACTION, remoteIp);
    }

    public void verifyForgotPassword(String token, String remoteIp) {
        verifyRequired(token, FORGOT_PASSWORD_ACTION, remoteIp);
    }

    public void verifyContact(String token, String remoteIp) {
        verifyRequired(token, CONTACT_ACTION, remoteIp);
    }

    private void verifyRequired(String token, String expectedAction, String remoteIp) {
        if (!captchaProperties.isEnabled()) {
            return;
        }
        if (!StringUtils.hasText(token)) {
            log.warn("CAPTCHA decision [action={}, decision=rejected, reason=missing_token, score={}, minimumScore={}]",
                    expectedAction, null, captchaProperties.getMinimumScore());
            throw new CaptchaVerificationException();
        }

        CaptchaVerificationResult result = captchaVerifier.verify(token, expectedAction, remoteIp);
        String rejectionReason = rejectionReason(result, expectedAction);
        if (rejectionReason != null) {
            log.warn("CAPTCHA decision [action={}, decision=rejected, reason={}, providerAction={}, score={}, minimumScore={}]",
                    expectedAction,
                    rejectionReason,
                    result.action(),
                    result.score(),
                    captchaProperties.getMinimumScore());
            throw new CaptchaVerificationException();
        }

        log.info("CAPTCHA decision [action={}, decision=accepted, score={}, minimumScore={}]",
                expectedAction,
                result.score(),
                captchaProperties.getMinimumScore());
    }

    private String rejectionReason(CaptchaVerificationResult result, String expectedAction) {
        if (!result.success()) {
            return result.failureReason() != null ? result.failureReason() : "provider_rejected";
        }
        if (!expectedAction.equals(result.action())) {
            return "action_mismatch";
        }
        if (result.score() == null) {
            return "missing_score";
        }
        if (result.score() < captchaProperties.getMinimumScore()) {
            return "score_below_threshold";
        }
        return null;
    }
}
