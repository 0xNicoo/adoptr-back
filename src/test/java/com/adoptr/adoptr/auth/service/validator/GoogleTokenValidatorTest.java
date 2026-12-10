package com.adoptr.adoptr.auth.service.validator;

import com.adoptr.adoptr.auth.error.AuthError;
import com.adoptr.adoptr.shared.exception.custom.ServiceUnavailableException;
import com.adoptr.adoptr.shared.exception.custom.UnauthorizedException;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.net.SocketTimeoutException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GoogleTokenValidatorTest {
    private static final String JWKS_URL = "https://www.googleapis.com/oauth2/v3/certs";
    private static final String CLIENT_ID = "adoptr-test.apps.googleusercontent.com";
    private static final String OTHER_CLIENT = "otra-app.apps.googleusercontent.com";
    private static final Instant NOW = Instant.parse("2026-11-15T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final RSAKey KEY = key("google-test-key");
    private static final RSAKey OTHER_KEY = key("other-test-key");

    private MockRestServiceServer jwks;
    private GoogleTokenValidator validator;

    @BeforeEach
    void setUp() {
        RestTemplate http = new RestTemplate();
        jwks = MockRestServiceServer.bindTo(http).build();
        validator = new GoogleTokenValidator(CLIENT_ID, CLOCK, http);
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://accounts.google.com", "accounts.google.com"})
    void aceptaAmbosEmisoresDeGoogleYExtraeLaIdentidad(String issuer) throws Exception {
        publicaClave();
        JWTClaimsSet claims = claims().issuer(issuer)
                .claim("email", "ana@example.com")
                .claim("name", "Ana")
                .claim("picture", "https://lh3.googleusercontent.com/a/foto")
                .claim("azp", CLIENT_ID)
                .build();

        var identity = validator.validate(firmar(claims, KEY, KEY.getKeyID(), JWSAlgorithm.RS256));

        assertThat(identity.providerUserId()).isEqualTo("google-user-id");
        assertThat(identity.email()).isEqualTo("ana@example.com");
        assertThat(identity.name()).isEqualTo("Ana");
        assertThat(identity.avatar()).isEqualTo("https://lh3.googleusercontent.com/a/foto");
        jwks.verify();
    }

    @Test
    void noNecesitaEmailNombreNiFotoParaIdentificarLaCuenta() throws Exception {
        publicaClave();
        var identity = validator.validate(firmar(claims().build(), KEY, KEY.getKeyID(), JWSAlgorithm.RS256));

        assertThat(identity.providerUserId()).isEqualTo("google-user-id");
        assertThat(identity.email()).isNull();
        assertThat(identity.name()).isNull();
        assertThat(identity.avatar()).isNull();
        jwks.verify();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("claimsInvalidos")
    void rechazaClaimsInvalidosAunqueLaFirmaSeaValida(String caso, Consumer<JWTClaimsSet.Builder> cambio) throws Exception {
        publicaClave();
        var builder = claims();
        cambio.accept(builder);

        esTokenInvalido(firmar(builder.build(), KEY, KEY.getKeyID(), JWSAlgorithm.RS256));
        jwks.verify();
    }

    private static Stream<Arguments> claimsInvalidos() {
        return Stream.of(
                caso("emisor distinto", c -> c.issuer("https://accounts.example.com")),
                caso("sin emisor", c -> c.issuer(null)),
                caso("audiencia de otra aplicación", c -> c.audience(OTHER_CLIENT)),
                caso("audiencia adicional no autorizada", c -> c.audience(List.of(CLIENT_ID, OTHER_CLIENT))),
                caso("sin audiencia", c -> c.audience(List.of())),
                caso("azp de otra aplicación", c -> c.claim("azp", OTHER_CLIENT)),
                caso("vencido", c -> c.expirationTime(Date.from(NOW.minusSeconds(1)))),
                caso("sin expiración", c -> c.expirationTime(null)),
                caso("todavía no vigente", c -> c.notBeforeTime(Date.from(NOW.plusSeconds(30)))),
                caso("sin sub", c -> c.subject(null)),
                caso("sub en blanco", c -> c.subject("  ")));
    }

    @Test
    void rechazaUnaFirmaQueNoCoincideConLaClavePublicada() throws Exception {
        publicaClave();
        esTokenInvalido(firmar(claims().build(), OTHER_KEY, KEY.getKeyID(), JWSAlgorithm.RS256));
        jwks.verify();
    }

    @Test
    void rechazaUnKidQueNoEstaPublicado() throws Exception {
        jwks.expect(ExpectedCount.manyTimes(), requestTo(JWKS_URL))
                .andRespond(withSuccess(new JWKSet(KEY.toPublicJWK()).toString(), MediaType.APPLICATION_JSON));
        esTokenInvalido(firmar(claims().build(), OTHER_KEY, OTHER_KEY.getKeyID(), JWSAlgorithm.RS256));
        jwks.verify();
    }

    @Test
    void rechazaTokensMalformadosSinFirmaOConOtroAlgoritmo() throws Exception {
        esTokenInvalido("no-es-un-jwt");
        esTokenInvalido(new PlainJWT(claims().build()).serialize());
        esTokenInvalido(firmar(claims().build(), KEY, KEY.getKeyID(), JWSAlgorithm.RS512));
    }

    @Test
    void noConfundeUnTimeoutDeGoogleConUnaCredencialInvalida() throws Exception {
        jwks.expect(requestTo(JWKS_URL)).andRespond(withException(new SocketTimeoutException()));
        String token = firmar(claims().build(), KEY, KEY.getKeyID(), JWSAlgorithm.RS256);

        assertThatThrownBy(() -> validator.validate(token))
                .isInstanceOfSatisfying(ServiceUnavailableException.class, ex ->
                        assertThat(ex.getCode()).isEqualTo(AuthError.GOOGLE_UNAVAILABLE.getCode()));
        jwks.verify();
    }

    @Test
    void rechazaClientIdSinConfigurar() {
        assertThatThrownBy(() -> new GoogleTokenValidator(" ", CLOCK, new RestTemplate()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("GOOGLE_CLIENT_ID");
    }

    private void publicaClave() {
        jwks.expect(requestTo(JWKS_URL))
                .andRespond(withSuccess(new JWKSet(KEY.toPublicJWK()).toString(), MediaType.APPLICATION_JSON));
    }

    private void esTokenInvalido(String token) {
        assertThatThrownBy(() -> validator.validate(token))
                .isInstanceOfSatisfying(UnauthorizedException.class, ex ->
                        assertThat(ex.getCode()).isEqualTo(AuthError.GOOGLE_TOKEN_INVALID.getCode()));
    }

    private static Arguments caso(String nombre, Consumer<JWTClaimsSet.Builder> cambio) {
        return Arguments.of(nombre, cambio);
    }

    private static JWTClaimsSet.Builder claims() {
        return new JWTClaimsSet.Builder().issuer("https://accounts.google.com").audience(CLIENT_ID)
                .subject("google-user-id").issueTime(Date.from(NOW.minusSeconds(5)))
                .expirationTime(Date.from(NOW.plusSeconds(300)));
    }

    private static String firmar(JWTClaimsSet claims, RSAKey key, String kid, JWSAlgorithm algorithm) throws JOSEException {
        SignedJWT token = new SignedJWT(new JWSHeader.Builder(algorithm).keyID(kid).build(), claims);
        token.sign(new RSASSASigner(key));
        return token.serialize();
    }

    private static RSAKey key(String kid) {
        try {
            return new RSAKeyGenerator(2048).keyID(kid).generate();
        } catch (JOSEException ex) {
            throw new IllegalStateException("No se pudo generar una clave RSA de prueba", ex);
        }
    }
}
