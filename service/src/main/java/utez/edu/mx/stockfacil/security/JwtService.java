package utez.edu.mx.stockfacil.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import utez.edu.mx.stockfacil.modules.users.User;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/** Emite y valida tokens de acceso de corta duración (HS256). */
@Service
public class JwtService {
    public static final String CLAIM_ROLE = "role";
    public static final String CLAIM_BUSINESS = "bid";

    private final SecretKey key;
    private final long accessMinutes;
    private final JwtEncoder encoder;

    public JwtService(@Value("${app.jwt.secret}") String secret,
                      @Value("${app.jwt.access-minutes}") long accessMinutes) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("ENV_JWT_SECRET debe tener al menos 32 caracteres");
        }
        this.key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        this.accessMinutes = accessMinutes;
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
    }

    public String createAccessToken(User user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("stockfacil")
                .subject(String.valueOf(user.getId()))
                .issuedAt(now)
                .expiresAt(now.plus(accessMinutes, ChronoUnit.MINUTES))
                .claim(CLAIM_ROLE, user.getRole().name())
                .claim(CLAIM_BUSINESS, user.getBusiness().getId())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    public long accessSeconds() {
        return accessMinutes * 60;
    }

    public JwtDecoder decoder() {
        return NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
    }
}
