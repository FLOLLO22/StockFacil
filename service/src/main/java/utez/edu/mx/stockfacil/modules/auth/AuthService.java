package utez.edu.mx.stockfacil.modules.auth;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import utez.edu.mx.stockfacil.kernel.ApiException;
import utez.edu.mx.stockfacil.modules.auth.AuthDtos.*;
import utez.edu.mx.stockfacil.modules.business.Business;
import utez.edu.mx.stockfacil.modules.business.BusinessRepository;
import utez.edu.mx.stockfacil.modules.users.Role;
import utez.edu.mx.stockfacil.modules.users.User;
import utez.edu.mx.stockfacil.modules.users.UserRepository;
import utez.edu.mx.stockfacil.security.*;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class AuthService {
    private static final Duration REUSE_LEEWAY = Duration.ofSeconds(20);
    private final UserRepository users;
    private final BusinessRepository businesses;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RateLimiter rateLimiter;

    @Value("${app.refresh.days}")
    private long refreshDays;

    @Value("${app.ratelimit.login-per-15min:5}")
    private int loginLimit;

    @Value("${app.ratelimit.register-per-hour:10}")
    private int registerLimit;

    /** Resultado interno: la sesión para el cuerpo y el refresh token en claro para la cookie. */
    public record Issued(SessionResponse session, String refreshToken) {
    }

    @Transactional
    public Issued login(LoginRequest req, String clientIp) {
        String email = req.email().trim().toLowerCase();
        String key = "login:" + clientIp + ":" + email;
        if (!rateLimiter.tryAcquire(key, loginLimit, Duration.ofMinutes(15))) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Demasiados intentos. Espera unos minutos e inténtalo de nuevo.");
        }
        User user = users.findByEmailWithBusiness(email)
                .filter(u -> passwordEncoder.matches(req.password(), u.getPasswordHash()))
                .orElseThrow(() -> ApiException.unauthorized("Correo o contraseña incorrectos"));
        if (!user.isActive()) {
            throw ApiException.forbidden("Tu cuenta está desactivada. Contacta al administrador del negocio.");
        }
        rateLimiter.reset(key);
        return issue(user);
    }

    @Transactional
    public Issued register(RegisterRequest req, String clientIp) {
        if (!rateLimiter.tryAcquire("register:" + clientIp, registerLimit, Duration.ofHours(1))) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Demasiados registros desde esta red. Intenta más tarde.");
        }
        String email = req.email().trim().toLowerCase();
        if (users.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("Ya existe una cuenta con ese correo");
        }
        Business business = businesses.save(new Business(req.businessName().trim()));
        User admin = new User();
        admin.setBusiness(business);
        admin.setName(req.name().trim());
        admin.setEmail(email);
        admin.setPasswordHash(passwordEncoder.encode(req.password()));
        admin.setRole(Role.ADMIN);
        users.save(admin);
        return issue(admin);
    }

    /** Rota el refresh token: el anterior queda revocado. Si se reutiliza uno revocado, se cierran todas las sesiones. */
    @Transactional(noRollbackFor = ApiException.class)
    public Issued refresh(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw ApiException.unauthorized("Sesión expirada");
        }
        RefreshToken stored = refreshTokens.findByHash(Tokens.sha256(rawToken))
                .orElseThrow(() -> ApiException.unauthorized("Sesión expirada"));
        Instant now = Instant.now();
        if (stored.getRevokedAt() != null) {
            // Margen de reutilización: una petición de renovación cancelada (recarga, cambio de red) puede dejar
            // al navegador con el token recién rotado. Dentro de este margen se trata como reintento legítimo;
            // fuera de él se considera robo y se cierran todas las sesiones.
            if (stored.getRevokedAt().isAfter(now.minus(REUSE_LEEWAY)) && stored.getExpiresAt().isAfter(now) && stored.getUser().isActive()) {
                return issue(stored.getUser());
            }
            refreshTokens.deleteAllForUser(stored.getUser().getId());
            throw ApiException.unauthorized("Sesión expirada");
        }
        if (stored.getExpiresAt().isBefore(now) || !stored.getUser().isActive()) {
            stored.setRevokedAt(now);
            throw ApiException.unauthorized("Sesión expirada");
        }
        stored.setRevokedAt(now);
        return issue(stored.getUser());
    }

    @Transactional
    public void logout(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        refreshTokens.deleteByHash(Tokens.sha256(rawToken));
    }

    @Transactional
    public void revokeAll(Long userId) {
        refreshTokens.deleteAllForUser(userId);
    }

    @Scheduled(cron = "0 15 3 * * *")
    @Transactional
    public void purgeExpired() {
        refreshTokens.deleteExpired(Instant.now().minus(1, ChronoUnit.DAYS));
    }

    private Issued issue(User user) {
        String raw = Tokens.random();
        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setTokenHash(Tokens.sha256(raw));
        token.setExpiresAt(Instant.now().plus(refreshDays, ChronoUnit.DAYS));
        refreshTokens.save(token);
        SessionUser su = new SessionUser(user.getId(), user.getName(), user.getEmail(), user.getRole().name(),
                user.getBusiness().getId(), user.getBusiness().getName());
        return new Issued(new SessionResponse(jwtService.createAccessToken(user), jwtService.accessSeconds(), su), raw);
    }
}
