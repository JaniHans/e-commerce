package backend.service;

import backend.config.JwtProperties;
import backend.dto.login.user.RefreshTokenDto;
import backend.entity.RefreshToken;
import backend.entity.User;
import backend.repository.RefreshTokenRepository;
import backend.repository.UserRepository;
import backend.security.RefreshTokenGenerator;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class RefreshTokenService {


    private final UserRepository userRepository;

    public RefreshTokenService(UserRepository userRepository, RefreshTokenRepository refreshTokenRepository, JwtProperties jwtProperties) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.jwtProperties = jwtProperties;
    }

    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtProperties jwtProperties;


    public RefreshTokenDto generateRefreshToken(UUID userId) {

        User user = userRepository.findById(userId).orElseThrow(() ->  new RuntimeException("User with this " + userId + " not found"));

        RefreshToken refreshToken = new RefreshToken();

        //! RefreshTokenGenerator
        byte refreshTokenArray[] = RefreshTokenGenerator.refreshToken();
        String token = RefreshTokenGenerator.transportToken(refreshTokenArray);
        refreshToken.setHashedToken(RefreshTokenGenerator.hashToken(refreshTokenArray));

        List<RefreshToken> refreshTokens = user.getRefreshTokens();


        refreshToken.setExpired(false);
        refreshToken.setRevoked(false);
        refreshToken.setCreatedAt(Instant.now());
        refreshToken.setExpiredAt(Instant.ofEpochSecond(jwtProperties.getRefreshExpiry().getSeconds()));
        user.getRefreshTokens().add(refreshToken);
        refreshToken.setUser(user);
        userRepository.save(user);
        refreshTokenRepository.save(refreshToken);

        return new RefreshTokenDto(token, refreshToken.getExpiredAt());
    }

    private void revokePreviousTokens(List<RefreshToken> refreshTokens) {
        //

    }
}
