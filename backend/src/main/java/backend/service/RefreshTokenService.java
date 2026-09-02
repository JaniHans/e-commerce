package backend.service;

import backend.config.JwtProperties;
import backend.dto.login.user.LogOutResponse;
import backend.dto.login.user.RefreshTokenDto;
import backend.dto.login.user.RefreshTokenRotationDto;
import backend.entity.RefreshToken;
import backend.entity.User;
import backend.exception.RefreshTokenExpiredException;
import backend.repository.RefreshTokenRepository;
import backend.repository.UserRepository;
import backend.security.RefreshTokenGenerator;

import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Slf4j
@Service
public class RefreshTokenService {


    public RefreshTokenService(UserRepository userRepository, RefreshTokenRepository refreshTokenRepository, JwtProperties jwtProperties, JwtTokenService jwtTokenService) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.jwtProperties = jwtProperties;
        this.jwtTokenService = jwtTokenService;
    }

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtProperties jwtProperties;
    private final JwtTokenService jwtTokenService;

    @Transactional
    public RefreshTokenDto issueInitialRefreshToken(UUID userId) {

        User user = userRepository.findById(userId).orElseThrow(() ->  new RuntimeException("User with this " + userId + " not found"));
        RefreshToken refreshToken = new RefreshToken();

        //! RefreshTokenGenerator
        byte refreshTokenArray[] = RefreshTokenGenerator.refreshToken();
        String token = RefreshTokenGenerator.transportToken(refreshTokenArray);
        refreshToken.setHashedToken(RefreshTokenGenerator.hashToken(refreshTokenArray));

        refreshToken.setFamilyId(UUID.randomUUID());
        refreshToken.setExpired(false);
        refreshToken.setRevoked(false);
        refreshToken.setCreatedAt(Instant.now());
        refreshToken.setExpiredAt(refreshToken.getCreatedAt().plusSeconds(jwtProperties.getRefreshExpiry().getSeconds()));

        user.getRefreshTokens().add(refreshToken);
        refreshToken.setUser(user);
        userRepository.save(user);
        refreshTokenRepository.save(refreshToken);

        return new RefreshTokenDto(token, jwtProperties.getRefreshExpiry());
    }

    @Transactional
    public RefreshTokenRotationDto rotateRefreshToken(String rawToken) {

        RefreshToken refreshToken = refreshTokenRepository.findRefreshTokenByHashedToken(RefreshTokenGenerator.hashToken(RefreshTokenGenerator.transportedTokenToBytes(rawToken))).orElseThrow(() -> new BadCredentialsException("Authentication failed, bad request"));

        // 1. first check expiry
        if (refreshToken.getExpiredAt().isBefore(Instant.now())) {
            refreshToken.setExpired(true);
            setRevoked(refreshToken);
            log.info("Expired token with id: {} and expiry at: {}", refreshToken.getFamilyId(), refreshToken.getExpiredAt());
            throw new RefreshTokenExpiredException("Token expired");
        }

        // 2. check if is revoked for example it could be not expired but logged out
        if (refreshToken.isRevoked()) {
         int count = refreshTokenRepository.revokeAllTokensInThatFamily(refreshToken.getFamilyId());
            log.info("Someone attempted access with old revokedToken with family id: {}", refreshToken.getFamilyId());
            log.info("Logged out all tokens from this family current count: {}", count);
            throw new BadCredentialsException("Authentication failed, bad request");
        }
        // revoke old token and continue to create a new one
        refreshToken.setRevoked(true);
        //!TODO save revoked token - was not saved before
        refreshTokenRepository.save(refreshToken);

        RefreshToken newRefreshToken = new RefreshToken();

        //! RefreshTokenGenerator
        byte refreshTokenArray[] = RefreshTokenGenerator.refreshToken();
        String token = RefreshTokenGenerator.transportToken(refreshTokenArray);
        newRefreshToken.setHashedToken(RefreshTokenGenerator.hashToken(refreshTokenArray));

        newRefreshToken.setFamilyId(refreshToken.getFamilyId());
        newRefreshToken.setExpired(false);
        newRefreshToken.setRevoked(false);
        newRefreshToken.setCreatedAt(Instant.now());
        newRefreshToken.setExpiredAt(newRefreshToken.getCreatedAt().plusSeconds(jwtProperties.getRefreshExpiry().getSeconds()));
        refreshToken.getUser().getRefreshTokens().add(newRefreshToken);
        newRefreshToken.setUser(refreshToken.getUser());
        refreshTokenRepository.save(newRefreshToken);

        String accessToken = jwtTokenService.generateAccessTokenOnRefresh(refreshToken.getUser());

        return new RefreshTokenRotationDto(
                token,
                jwtProperties.getRefreshExpiry(),
                accessToken,
                GreetingName.firstNameOf(refreshToken.getUser()));
    }

    /**
     * finds the cookie from repo, logs error if cant find it
     * revoces the cookies
     * @return - success and when
     */
    public void logout(String rawRefreshToken) {

    RefreshToken refreshToken = refreshTokenRepository.findRefreshTokenByHashedToken(RefreshTokenGenerator.hashToken(RefreshTokenGenerator.transportedTokenToBytes(rawRefreshToken))).orElseThrow(() -> new BadCredentialsException("Authentication failed, bad request"));
    setRevoked(refreshToken);
    refreshTokenRepository.save(refreshToken);
    log.info("Revoked token on logout: {} successfully", rawRefreshToken);

    }

    @Transactional
    public int revokeAllForUser(UUID userId) {
        return refreshTokenRepository.revokeAllActiveTokensForUser(userId, Instant.now());
    }


    private void setRevoked(RefreshToken refreshToken) {
        refreshToken.setRevoked(true);
        refreshToken.setRevokedAt(Instant.now());
    }
}
