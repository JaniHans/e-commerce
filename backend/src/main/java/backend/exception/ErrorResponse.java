package backend.exception;

import lombok.Getter;

@Getter
public class ErrorResponse {

    private final String error;
    private final int status;

    public ErrorResponse(String error, int status) {
        this.error = error;
        this.status = status;
    }

}