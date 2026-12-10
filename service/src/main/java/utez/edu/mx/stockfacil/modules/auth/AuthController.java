package utez.edu.mx.stockfacil.modules.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import utez.edu.mx.stockfacil.kernel.ApiResponse;
import utez.edu.mx.stockfacil.modules.auth.AuthDtos.*;

import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AuthController {
    static final String COOKIE = "sf_refresh";

    private final AuthService authService;

    @Value("${app.cookie.secure}")
    private boolean secureCookie;

    @Value("${app.refresh.days}")
    private long refreshDays;

    @GetMapping("/health")
    public ResponseEntity<ApiResponse<Map<String, String>>> health() {
        return ApiResponse.ok(Map.of("status", "UP"));
    }

    @PostMapping("/auth/login")
    public ResponseEntity<ApiResponse<SessionResponse>> login(@Valid @RequestBody LoginRequest req, HttpServletRequest http) {
        return withCookie(HttpStatus.OK, "Bienvenido", authService.login(req, http.getRemoteAddr()));
    }

    @PostMapping("/auth/register")
    public ResponseEntity<ApiResponse<SessionResponse>> register(@Valid @RequestBody RegisterRequest req, HttpServletRequest http) {
        return withCookie(HttpStatus.CREATED, "Negocio registrado", authService.register(req, http.getRemoteAddr()));
    }

    @PostMapping("/auth/refresh")
    public ResponseEntity<ApiResponse<SessionResponse>> refresh(@CookieValue(name = COOKIE, required = false) String token) {
        return withCookie(HttpStatus.OK, "Sesión renovada", authService.refresh(token));
    }

    @PostMapping("/auth/logout")
    public ResponseEntity<ApiResponse<Object>> logout(@CookieValue(name = COOKIE, required = false) String token) {
        authService.logout(token);
        ResponseCookie clear = cookie("", Duration.ZERO);
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, clear.toString())
                .body(new ApiResponse<>("Sesión cerrada", null, false, 200));
    }

    private ResponseEntity<ApiResponse<SessionResponse>> withCookie(HttpStatus status, String msg, AuthService.Issued issued) {
        ResponseCookie c = cookie(issued.refreshToken(), Duration.ofDays(refreshDays));
        return ResponseEntity.status(status).header(HttpHeaders.SET_COOKIE, c.toString())
                .body(new ApiResponse<>(msg, issued.session(), false, status.value()));
    }

    private ResponseCookie cookie(String value, Duration maxAge) {
        return ResponseCookie.from(COOKIE, value)
                .httpOnly(true)
                .secure(secureCookie)
                .sameSite("Strict")
                .path("/api/auth")
                .maxAge(maxAge)
                .build();
    }
}
