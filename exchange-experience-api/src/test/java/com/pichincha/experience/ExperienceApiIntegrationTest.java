package com.pichincha.experience;

import com.pichincha.experience.client.GoRestClient;
import com.pichincha.experience.client.SupportClient;
import com.pichincha.experience.client.dto.GoRestUser;
import com.pichincha.experience.client.dto.SupportOperationRequest;
import com.pichincha.experience.client.dto.SupportOperationResponse;
import com.pichincha.experience.client.dto.SupportRateResponse;
import com.pichincha.experience.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * Prueba el flujo HTTP completo de la API de Experiencia (seguridad, validación, errores)
 * simulando GoREST y la API de Soporte.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class ExperienceApiIntegrationTest {

    @Autowired
    private WebTestClient client;

    @Autowired
    private JwtEncoder jwtEncoder;

    @MockitoBean
    private GoRestClient goRestClient;
    @MockitoBean
    private SupportClient supportClient;

    @Test
    void exchangeWithoutTokenReturns401() {
        client.post().uri("/api/exchange")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("userId", 1, "amount", 100, "fromCurrency", "USD", "toCurrency", "PEN"))
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody()
                .jsonPath("$.code").isEqualTo("UNAUTHORIZED");
    }

    @Test
    void exchangeWithInvalidTokenReturns401() {
        client.post().uri("/api/exchange")
                .header("Authorization", "Bearer token-falso")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("userId", 1, "amount", 100, "fromCurrency", "USD", "toCurrency", "PEN"))
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void issuedTokenIsSignedWithRs256() {
        String token = registerAndLogin("rsa", "secreto123");
        String header = new String(Base64.getUrlDecoder().decode(token.split("\\.")[0]), StandardCharsets.UTF_8);

        assertThat(header).contains("\"alg\":\"RS256\"").contains("\"kid\"");
    }

    @Test
    void tokenSignedWithAnotherKeyReturns401() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair attackerKeys = generator.generateKeyPair();
        RSAKey attackerKey = new RSAKey.Builder((RSAPublicKey) attackerKeys.getPublic())
                .privateKey((RSAPrivateKey) attackerKeys.getPrivate()).keyID("otra").build();
        JwtEncoder attackerEncoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(attackerKey)));

        String forged = encode(attackerEncoder, "exchange-experience-api");

        callExchangeWith(forged).expectStatus().isUnauthorized();
    }

    @Test
    void tokenWithWrongIssuerReturns401() {
        // Firmado con la clave correcta, pero con otro issuer
        String wrongIssuer = encode(jwtEncoder, "otro-emisor");

        callExchangeWith(wrongIssuer).expectStatus().isUnauthorized();
    }

    @Test
    void registerTokenAndExchange() {
        String token = registerAndLogin("maria", "secreto123");

        when(goRestClient.findUser(7012345L))
                .thenReturn(Mono.just(new GoRestUser(7012345L, "Ravi Sharma", "r@x.com", "active")));
        when(supportClient.findRate("USD", "PEN"))
                .thenReturn(Mono.just(new SupportRateResponse(1L, "USD", "PEN", new BigDecimal("3.75"))));
        when(supportClient.saveOperation(any(), eq("maria"))).thenAnswer(invocation -> {
            SupportOperationRequest op = invocation.getArgument(0);
            return Mono.just(new SupportOperationResponse(5L, op.userId(), op.userName(), op.amount(), op.fromCurrency(),
                    op.toCurrency(), op.exchangeRate(), op.convertedAmount(), LocalDateTime.now(), "maria"));
        });

        client.post().uri("/api/exchange")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("userId", 7012345, "amount", 100, "fromCurrency", "USD", "toCurrency", "PEN"))
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.operationId").isEqualTo(5)
                .jsonPath("$.userName").isEqualTo("Ravi Sharma")
                .jsonPath("$.convertedAmount").isEqualTo(375.00)
                .jsonPath("$.requestedBy").isEqualTo("maria");
    }

    @Test
    void exchangeWithUnknownUserReturns404() {
        String token = registerAndLogin("pedro", "secreto123");

        when(goRestClient.findUser(999L)).thenReturn(Mono.error(ApiException.userNotFound(999L)));
        when(supportClient.findRate(anyString(), anyString()))
                .thenReturn(Mono.just(new SupportRateResponse(1L, "USD", "PEN", new BigDecimal("3.75"))));

        client.post().uri("/api/exchange")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("userId", 999, "amount", 100, "fromCurrency", "USD", "toCurrency", "PEN"))
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.code").isEqualTo("USER_NOT_FOUND");
    }

    @Test
    void exchangeWithInvalidBodyReturns400() {
        String token = registerAndLogin("lucia", "secreto123");

        client.post().uri("/api/exchange")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("userId", 1, "amount", -5, "fromCurrency", "DOLAR", "toCurrency", "PEN"))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.code").isEqualTo("VALIDATION_ERROR");
    }

    @Test
    void duplicateRegisterReturns409() {
        registerAndLogin("carlos", "secreto123");

        client.post().uri("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("username", "carlos", "password", "otraClave1"))
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.code").isEqualTo("USER_ALREADY_EXISTS");
    }

    @Test
    void wrongPasswordReturns401() {
        registerAndLogin("sofia", "secreto123");

        client.post().uri("/auth/token")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("username", "sofia", "password", "incorrecta"))
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody()
                .jsonPath("$.code").isEqualTo("INVALID_CREDENTIALS");
    }

    private static String encode(JwtEncoder encoder, String issuer) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject("intruso")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(600))
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims))
                .getTokenValue();
    }

    private WebTestClient.ResponseSpec callExchangeWith(String token) {
        return client.post().uri("/api/exchange")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("userId", 1, "amount", 100, "fromCurrency", "USD", "toCurrency", "PEN"))
                .exchange();
    }

    private String registerAndLogin(String username, String password) {
        client.post().uri("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("username", username, "password", password))
                .exchange()
                .expectStatus().isCreated();

        Map<?, ?> token = client.post().uri("/auth/token")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("username", username, "password", password))
                .exchange()
                .expectStatus().isOk()
                .expectBody(Map.class)
                .returnResult().getResponseBody();
        return (String) token.get("accessToken");
    }
}
