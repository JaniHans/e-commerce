package backend.controller;

import backend.dto.twofactor.RecoveryCodesRegenerateRequest;
import backend.dto.twofactor.RecoveryCodesResponse;
import backend.dto.twofactor.TotpConfirmRequest;
import backend.dto.twofactor.TotpDisableRequest;
import backend.dto.twofactor.TotpSetupResponse;
import backend.dto.twofactor.TwoFactorStatusResponse;
import backend.service.twofactor.TwoFactorEnrollmentService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Authenticated TOTP enrollment and management endpoints.
 * <p>
 * Every endpoint resolves the acting user from the validated app JWT subject, never from
 * a client-supplied identifier. The TOTP secret itself is never returned after enrollment.
 * </p>
 */
@RestController
@RequestMapping("/api/account/2fa")
public class TwoFactorAccountController {

    private final TwoFactorEnrollmentService enrollmentService;

    public TwoFactorAccountController(TwoFactorEnrollmentService enrollmentService) {
        this.enrollmentService = enrollmentService;
    }

    @GetMapping("/status")
    public ResponseEntity<TwoFactorStatusResponse> status(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(new TwoFactorStatusResponse(enrollmentService.isEnabled(currentUserId(jwt))));
    }

    @PostMapping("/totp/setup")
    public ResponseEntity<TotpSetupResponse> setup(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(enrollmentService.setupTotp(currentUserId(jwt)));
    }

    @PostMapping("/totp/confirm")
    public ResponseEntity<RecoveryCodesResponse> confirm(
            @AuthenticationPrincipal Jwt jwt,
            @RequestBody @Valid TotpConfirmRequest request) {
        List<String> recoveryCodes = enrollmentService.confirmTotp(currentUserId(jwt), request.code());
        return ResponseEntity.ok(new RecoveryCodesResponse(recoveryCodes));
    }

    @PostMapping("/totp/disable")
    public ResponseEntity<Void> disable(
            @AuthenticationPrincipal Jwt jwt,
            @RequestBody @Valid TotpDisableRequest request) {
        enrollmentService.disableTotp(currentUserId(jwt), request.code());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/recovery-codes")
    public ResponseEntity<RecoveryCodesResponse> regenerateRecoveryCodes(
            @AuthenticationPrincipal Jwt jwt,
            @RequestBody @Valid RecoveryCodesRegenerateRequest request) {
        List<String> recoveryCodes = enrollmentService.regenerateRecoveryCodes(currentUserId(jwt), request.code());
        return ResponseEntity.ok(new RecoveryCodesResponse(recoveryCodes));
    }

    private UUID currentUserId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
