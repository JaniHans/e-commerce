package backend.security.captcha;

import backend.config.CaptchaProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Slf4j
@Component
@RequiredArgsConstructor
public class GoogleRecaptchaVerifier implements CaptchaVerifier {

    private static final String SITE_VERIFY_URL = "https://www.google.com/recaptcha/api/siteverify";

    private final RestClient.Builder restClientBuilder;
    private final CaptchaProperties captchaProperties;

    @Override
    public CaptchaVerificationResult verify(String token, String action, String remoteIp) {
        if (!"google-recaptcha-v3".equalsIgnoreCase(captchaProperties.getProvider())) {
            return CaptchaVerificationResult.failure("unsupported_provider");
        }
        if (!StringUtils.hasText(token)) {
            return CaptchaVerificationResult.failure("missing_token");
        }

        try {
            GoogleRecaptchaResponse response = restClientBuilder.build()
                    .post()
                    .uri(SITE_VERIFY_URL)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(verificationRequest(token, remoteIp))
                    .retrieve()
                    .body(GoogleRecaptchaResponse.class);

            if (response == null || !response.success()) {
                return CaptchaVerificationResult.failure("provider_rejected");
            }
            return CaptchaVerificationResult.success(response.action(), response.score());
        } catch (RestClientException ex) {
            log.warn("CAPTCHA provider verification failed [provider={}, action={}]",
                    captchaProperties.getProvider(), action, ex);
            return CaptchaVerificationResult.failure("provider_error");
        }
    }

    private MultiValueMap<String, String> verificationRequest(String token, String remoteIp) {
        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("secret", captchaProperties.getSecret());
        body.add("response", token);
        if (StringUtils.hasText(remoteIp)) {
            body.add("remoteip", remoteIp);
        }
        return body;
    }

    private record GoogleRecaptchaResponse(
            boolean success,
            Double score,
            String action,
            @JsonProperty("challenge_ts") String challengeTimestamp,
            String hostname
    ) {
    }
}
