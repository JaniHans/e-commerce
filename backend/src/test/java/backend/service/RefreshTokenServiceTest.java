package backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import backend.config.JwtProperties;
import backend.dto.login.user.RefreshTokenDto;
import backend.dto.login.user.RefreshTokenRotationDto;
import backend.entity.RefreshToken;
import backend.entity.User;
import backend.exception.RefreshTokenExpiredException;
import backend.repository.RefreshTokenRepository;
import backend.repository.UserRepository;
import backend.security.RefreshTokenGenerator;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private JwtTokenService jwtTokenService;

    private JwtProperties jwtProperties;
    private RefreshTokenService refreshTokenService;

    @BeforeEach
    void setUp() {
        jwtProperties = new JwtProperties();
        jwtProperties.setRefreshExpiry(Duration.ofDays(7));
        refreshTokenService = new RefreshTokenService(
                userRepository,
                refreshTokenRepository,
                jwtProperties,
                jwtTokenService
        );
    }

    @Test
    void initialRefreshTokenStoresHashAndUsesConfiguredExpiry() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        RefreshTokenDto tokenDto = refreshTokenService.issueInitialRefreshToken(userId);

        ArgumentCaptor<RefreshToken> tokenCaptor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(tokenCaptor.capture());
        RefreshToken storedToken = tokenCaptor.getValue();

        String hashOfTransportToken = RefreshTokenGenerator.hashToken(
                RefreshTokenGenerator.transportedTokenToBytes(tokenDto.getRefreshToken())
        );
        assertThat(storedToken.getHashedToken()).isEqualTo(hashOfTransportToken);
        assertThat(storedToken.getHashedToken()).isNotEqualTo(tokenDto.getRefreshToken());
        assertThat(storedToken.getExpiredAt()).isEqualTo(storedToken.getCreatedAt().plus(jwtProperties.getRefreshExpiry()));
        assertThat(storedToken.isExpired()).isFalse();
        assertThat(storedToken.isRevoked()).isFalse();
        assertThat(storedToken.getFamilyId()).isNotNull();
    }

    @Test
    void rotationRevokesOldTokenAndPersistsNewHashedToken() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("shopper@example.test");
        UUID familyId = UUID.randomUUID();
        byte[] rawBytes = "refresh-token-for-rotation".getBytes();
        String rawToken = RefreshTokenGenerator.transportToken(rawBytes);
        RefreshToken oldToken = refreshToken(user, familyId, RefreshTokenGenerator.hashToken(rawBytes));
        oldToken.setExpiredAt(Instant.now().plus(Duration.ofDays(1)));

        when(refreshTokenRepository.findRefreshTokenByHashedToken(RefreshTokenGenerator.hashToken(rawBytes)))
                .thenReturn(Optional.of(oldToken));
        when(jwtTokenService.generateAccessTokenOnRefresh(user)).thenReturn("new-access-token");

        RefreshTokenRotationDto rotation = refreshTokenService.rotateRefreshToken(rawToken);

        ArgumentCaptor<RefreshToken> tokenCaptor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository, times(2)).save(tokenCaptor.capture());
        RefreshToken savedRevokedToken = tokenCaptor.getAllValues().get(0);
        RefreshToken newToken = tokenCaptor.getAllValues().get(1);

        assertThat(savedRevokedToken).isSameAs(oldToken);
        assertThat(oldToken.isRevoked()).isTrue();
        assertThat(newToken.getFamilyId()).isEqualTo(familyId);
        assertThat(newToken.getUser()).isSameAs(user);
        assertThat(newToken.getHashedToken()).isEqualTo(RefreshTokenGenerator.hashToken(
                RefreshTokenGenerator.transportedTokenToBytes(rotation.getRefreshToken())
        ));
        assertThat(newToken.getHashedToken()).isNotEqualTo(oldToken.getHashedToken());
        assertThat(newToken.getExpiredAt()).isEqualTo(newToken.getCreatedAt().plus(jwtProperties.getRefreshExpiry()));
        assertThat(rotation.getAccessToken()).isEqualTo("new-access-token");
        assertThat(rotation.getFirstName()).isNull();
    }

    @Test
    void reusingRevokedTokenRevokesWholeFamily() {
        User user = new User();
        UUID familyId = UUID.randomUUID();
        byte[] rawBytes = "already-revoked-refresh".getBytes();
        RefreshToken revokedToken = refreshToken(user, familyId, RefreshTokenGenerator.hashToken(rawBytes));
        revokedToken.setExpiredAt(Instant.now().plus(Duration.ofDays(1)));
        revokedToken.setRevoked(true);

        when(refreshTokenRepository.findRefreshTokenByHashedToken(RefreshTokenGenerator.hashToken(rawBytes)))
                .thenReturn(Optional.of(revokedToken));

        assertThatThrownBy(() -> refreshTokenService.rotateRefreshToken(RefreshTokenGenerator.transportToken(rawBytes)))
                .isInstanceOf(BadCredentialsException.class);

        verify(refreshTokenRepository).revokeAllTokensInThatFamily(familyId);
        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));
    }

    @Test
    void expiredRefreshTokenIsRejectedBeforeReplacementCredentialsAreCreated() {
        User user = new User();
        byte[] rawBytes = "expired-refresh-token".getBytes();
        RefreshToken expiredToken = refreshToken(user, UUID.randomUUID(), RefreshTokenGenerator.hashToken(rawBytes));
        expiredToken.setExpiredAt(Instant.now().minus(Duration.ofMinutes(1)));

        when(refreshTokenRepository.findRefreshTokenByHashedToken(RefreshTokenGenerator.hashToken(rawBytes)))
                .thenReturn(Optional.of(expiredToken));

        assertThatThrownBy(() -> refreshTokenService.rotateRefreshToken(RefreshTokenGenerator.transportToken(rawBytes)))
                .isInstanceOf(RefreshTokenExpiredException.class)
                .hasMessage("Token expired");

        assertThat(expiredToken.isExpired()).isTrue();
        assertThat(expiredToken.isRevoked()).isTrue();
        assertThat(expiredToken.getRevokedAt()).isNotNull();
        verify(jwtTokenService, never()).generateAccessTokenOnRefresh(any(User.class));
        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));
    }

    @Test
    void revokeAllForUserMarksActiveTokensRevokedThroughRepository() {
        UUID userId = UUID.randomUUID();
        when(refreshTokenRepository.revokeAllActiveTokensForUser(eq(userId), any(Instant.class)))
                .thenReturn(2);

        int revokedCount = refreshTokenService.revokeAllForUser(userId);

        assertThat(revokedCount).isEqualTo(2);
        verify(refreshTokenRepository).revokeAllActiveTokensForUser(eq(userId), any(Instant.class));
    }

    private static RefreshToken refreshToken(User user, UUID familyId, String hashedToken) {
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUser(user);
        refreshToken.setFamilyId(familyId);
        refreshToken.setHashedToken(hashedToken);
        refreshToken.setCreatedAt(Instant.now());
        user.getRefreshTokens().add(refreshToken);
        return refreshToken;
    }
}
