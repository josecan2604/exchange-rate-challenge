package com.pichincha.experience.security;

import com.pichincha.experience.config.JwtProperties;
import com.pichincha.experience.dto.TokenResponse;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

@Service
public class JwtService {

    private final JwtEncoder encoder;
    private final JwtProperties properties;

    public JwtService(JwtEncoder encoder, JwtProperties properties) {
        this.encoder = encoder;
        this.properties = properties;
    }

    public TokenResponse generate(String username) {
        Instant now = Instant.now();
        Duration validity = Duration.ofMinutes(properties.expirationMinutes());

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .subject(username)
                .issuedAt(now)
                .expiresAt(now.plus(validity))
                .build();
        // RS256: se firma con la clave privada; el kid del par se agrega automáticamente
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).build();

        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new TokenResponse(token, "Bearer", validity.toSeconds());
    }
}
