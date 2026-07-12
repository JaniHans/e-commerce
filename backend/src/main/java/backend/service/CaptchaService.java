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

    private final CaptchaProperties captchaProperties;
    private final CaptchaVerifier captchaVerifier;

    public void verifyRegistration(String token, String remoteIp) {
        verifyRequired(token, REGISTRATION_ACTION, remoteIp);
    }

    public void verifyForgotPassword(String token, String remoteIp) {
        verifyRequired(token, FORGOT_PASSWORD_ACTION, remoteIp);
    }

    public void verifyLoginIfRequired(String identifier, String token, String remoteIp) {
        if (captchaProperties.getLoginRequiredMode() == CaptchaProperties.LoginRequiredMode.OFF) {
            return;
        }
        verifyRequired(token, "login", remoteIp);
    }

    private void verifyRequired(String token, String expectedAction, String remoteIp) {
        if (!captchaProperties.isEnabled()) {
            return;
        }
        if (!StringUtils.hasText(token)) {
            log.warn("CAPTCHA verification rejected [action={}, reason=missing_token]", expectedAction);
            throw new CaptchaVerificationException();
        }

        CaptchaVerificationResult result = captchaVerifier.verify(token, expectedAction, remoteIp);
        if (!isAccepted(result, expectedAction)) {
            log.warn("CAPTCHA verification rejected [action={}, reason={}, scorePresent={}]",
                    expectedAction,
                    result.failureReason(),
                    result.score() != null);
            throw new CaptchaVerificationException();
        }
    }

    private boolean isAccepted(CaptchaVerificationResult result, String expectedAction) {
        return result.success()
                && expectedAction.equals(result.action())
                && result.score() != null
                && result.score() >= captchaProperties.getMinimumScore();
    }
}
