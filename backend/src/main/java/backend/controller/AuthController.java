package backend.controller;

import backend.config.JwtProperties;
import backend.dto.login.user.AuthResponse;
import backend.dto.login.user.ForgotPasswordRequest;
import backend.dto.login.user.ForgotPasswordResponse;
import backend.dto.login.user.LoginRequest;
import backend.dto.login.user.LoginResponse;
import backend.dto.login.user.RefreshTokenDto;
import backend.dto.login.user.RefreshTokenRotationDto;
import backend.dto.login.user.ResetPasswordRequest;
import backend.dto.login.user.ResetPasswordResponse;
import backend.dto.login.user.SignUpRequest;
import backend.dto.login.user.SignUpResponse;
import backend.interfaces.RefreshCookieToken;
import backend.service.AuthCookieService;
import backend.service.AuthService;
import backend.service.PasswordRecoveryService;
import backend.service.PasswordResetRequestMetadata;
import backend.service.RefreshTokenService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api")

public class AuthController {

    private static final Logger logger = LoggerFactory.getLogger(AuthController.class);
    private final AuthService authService;
    private final RefreshTokenService refreshTokenService;
    private final JwtProperties jwtProperties;
    private final AuthCookieService authCookieService;
    private final PasswordRecoveryService passwordRecoveryService;

    public AuthController(
            AuthService authService,
            RefreshTokenService refreshTokenService,
            JwtProperties jwtProperties,
            AuthCookieService authCookieService,
            PasswordRecoveryService passwordRecoveryService) {
        this.authService = authService;
        this.refreshTokenService = refreshTokenService;
        this.jwtProperties = jwtProperties;
        this.authCookieService = authCookieService;
        this.passwordRecoveryService = passwordRecoveryService;
    }
    @GetMapping("/demo")
    public String demo() {

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        logger.info("User is authenticated: {}, user principal: {}, user authorities: {}", authentication.getName(), authentication.getPrincipal(), authentication.getAuthorities());

        return "You are authenticated";
    }
    @PostMapping("/auth/login")
    public ResponseEntity<LoginResponse> login(@RequestBody @Valid LoginRequest loginRequest, HttpServletResponse httpResponse) {

        LoginResponse response = authService.login(loginRequest);
        // call refreshTokenService
        RefreshTokenDto tokenDto = refreshTokenService.issueInitialRefreshToken(UUID.fromString(response.getId()));
        //add new cookie
        authCookieService.addCookieForTheBrowser(tokenDto, httpResponse);
        //add new cookie
        return ResponseEntity.ok(response);
    }

    @PostMapping("/auth/register")
    public ResponseEntity<SignUpResponse> signup(@RequestBody @Valid SignUpRequest signUpRequest) {
        SignUpResponse response = authService.register(signUpRequest);
        URI location = URI.create("/api/users/" + response.getId());

        return ResponseEntity.created(location).body(response);
    }

    @PostMapping("/auth/password/forgot")
    public ResponseEntity<ForgotPasswordResponse> forgotPassword(
            @RequestBody @Valid ForgotPasswordRequest forgotPasswordRequest,
            HttpServletRequest request) {
        PasswordResetRequestMetadata metadata = new PasswordResetRequestMetadata(
                request.getRemoteAddr(),
                request.getHeader("User-Agent")
        );
        String message = passwordRecoveryService.requestReset(forgotPasswordRequest.getEmail(), metadata);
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

    @PostMapping("/auth/refresh")
    public ResponseEntity<AuthResponse> refresh(HttpServletRequest request, HttpServletResponse httpResponse) {

        String cookie = authCookieService.getCookieValue(request);
        if (cookie.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.UNAUTHORIZED);
        }
        RefreshTokenRotationDto refreshTokenRotationDto = refreshTokenService.rotateRefreshToken(cookie);
        authCookieService.addCookieForTheBrowser(refreshTokenRotationDto, httpResponse);
        return ResponseEntity.ok(new AuthResponse(refreshTokenRotationDto.getAccessToken(), "Bearer", jwtProperties.getAccessExpiry().getSeconds(), "You are again authenticated!"));
    }

    /**
     * logs out and clears the cookies
     * returns true old refresh token is being revocated alongside its family members
     * @param request
     * @return
     */
    @PostMapping("/auth/logout")
    public ResponseEntity logout(HttpServletRequest request, HttpServletResponse httpResponse) {
        String cookie = authCookieService.getCookieValue(request);
        if (cookie.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.UNAUTHORIZED);
        }
        refreshTokenService.logout(cookie); //
        //remove cookie
        authCookieService.removeCookieForTheBrowser(httpResponse);
        return ResponseEntity.noContent().build();
    }

}

