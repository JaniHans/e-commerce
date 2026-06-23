package backend.security.captcha;

public record CaptchaVerificationResult(
        boolean success,
        String action,
        Double score,
        String failureReason
) {

    public static CaptchaVerificationResult success(String action, Double score) {
        return new CaptchaVerificationResult(true, action, score, null);
    }

    public static CaptchaVerificationResult failure(String failureReason) {
        return new CaptchaVerificationResult(false, null, null, failureReason);
    }
}
