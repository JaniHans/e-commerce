package backend.security.captcha;

public interface CaptchaVerifier {

    CaptchaVerificationResult verify(String token, String action, String remoteIp);
}
