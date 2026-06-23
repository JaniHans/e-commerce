package backend.exception;

public class CaptchaVerificationException extends RuntimeException {

    public CaptchaVerificationException() {
        super("Could not verify this request.");
    }
}
