package com.adoptr.adoptr.auth.service.validator;

import com.adoptr.adoptr.auth.error.AuthError;
import com.adoptr.adoptr.auth.util.AuthUser;
import com.adoptr.adoptr.shared.exception.custom.ServiceUnavailableException;
import com.adoptr.adoptr.shared.exception.custom.UnauthorizedException;
import com.nimbusds.jose.RemoteKeySourceException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.MappedJwtClaimSetConverter;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Service;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestOperations;
import org.springframework.web.client.RestTemplate;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@Service
public class GoogleTokenValidator {
    private static final String GOOGLE_JWKS_URL = "https://www.googleapis.com/oauth2/v3/certs";
    private static final List<String> GOOGLE_ISSUERS = List.of("https://accounts.google.com", "accounts.google.com");
    private static final String AUTHORIZED_PARTY = "azp";

    private final NimbusJwtDecoder decoder;

    @Autowired
    public GoogleTokenValidator(@Value("${auth.google.client-id}") String clientId, Clock clock) {
        this(clientId, clock, jwksHttpClient());
    }

    GoogleTokenValidator(String clientId, Clock clock, RestOperations http) {
        Assert.hasText(clientId, "GOOGLE_CLIENT_ID es obligatorio");
        decoder = NimbusJwtDecoder.withJwkSetUri(GOOGLE_JWKS_URL)
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .restOperations(http)
                .build();
        // Google también documenta un emisor sin esquema: conservar su valor literal.
        decoder.setClaimSetConverter(MappedJwtClaimSetConverter.withDefaults(Map.of(JwtClaimNames.ISS, value -> value)));
        JwtTimestampValidator timestamp = new JwtTimestampValidator(Duration.ZERO);
        timestamp.setClock(clock);
        timestamp.setAllowEmptyExpiryClaim(false);
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(timestamp,
                new JwtClaimValidator<String>(JwtClaimNames.ISS, iss -> iss != null && GOOGLE_ISSUERS.contains(iss)),
                new JwtClaimValidator<List<String>>(JwtClaimNames.AUD, List.of(clientId)::equals),
                new JwtClaimValidator<Object>(AUTHORIZED_PARTY, azp -> azp == null || clientId.equals(azp)),
                new JwtClaimValidator<String>(JwtClaimNames.SUB, StringUtils::hasText)));
    }

    public AuthUser validate(String idToken) {
        try {
            Jwt jwt = decoder.decode(idToken);
            return new AuthUser(jwt.getSubject(), optionalText(jwt, "email"), optionalText(jwt, "name"),
                    optionalText(jwt, "picture"));
        } catch (JwtException ex) {
            // No exponer ni registrar el token o el detalle interno del decoder.
            if (ex.getCause() instanceof RemoteKeySourceException) {
                throw new ServiceUnavailableException(AuthError.GOOGLE_UNAVAILABLE);
            }
            throw new UnauthorizedException(AuthError.GOOGLE_TOKEN_INVALID);
        }
    }

    private static String optionalText(Jwt jwt, String claim) {
        return jwt.getClaims().get(claim) instanceof String text ? text : null;
    }

    private static RestTemplate jwksHttpClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(2));
        return new RestTemplate(factory);
    }
}
