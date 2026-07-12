package backend.controller;

import backend.dto.login.user.ForgotPasswordRequest;
import backend.dto.login.user.ForgotPasswordResponse;
import backend.dto.login.user.ResetPasswordRequest;
import backend.dto.login.user.ResetPasswordResponse;
import backend.dto.passwordrecovery.PasswordResetRequestMetadata;
import backend.service.PasswordRecoveryService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/api")
public class PasswordRecoveryController {

    public PasswordRecoveryController(PasswordRecoveryService passwordRecoveryService) {
        this.passwordRecoveryService = passwordRecoveryService;
    }

    private final PasswordRecoveryService passwordRecoveryService;


    @PostMapping("/auth/password/forgot")
    public ResponseEntity<ForgotPasswordResponse> forgotPassword(
            @RequestBody @Valid ForgotPasswordRequest forgotPasswordRequest,
            HttpServletRequest request) {
        PasswordResetRequestMetadata metadata = new PasswordResetRequestMetadata(
                request.getRemoteAddr(),
                request.getHeader("User-Agent")
        );
        String message = passwordRecoveryService.requestReset(
                forgotPasswordRequest.getEmail(),
                forgotPasswordRequest.getCaptchaToken(),
                metadata
        );
        return ResponseEntity.ok(new ForgotPasswordResponse(message, true));
    }

    @PostMapping("/auth/password/reset")
    public ResponseEntity<ResetPasswordResponse> resetPassword(
            @RequestBody @Valid ResetPasswordRequest resetPasswordRequest) {
        String message = passwordRecoveryService.resetPassword(
                resetPasswordRequest.getToken(),
                resetPasswordRequest.getNewPassword()
        );
        return ResponseEntity.ok(new ResetPasswordResponse(message, true));
    }
}
