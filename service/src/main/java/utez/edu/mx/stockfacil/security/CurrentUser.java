package utez.edu.mx.stockfacil.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import utez.edu.mx.stockfacil.kernel.ApiException;
import utez.edu.mx.stockfacil.modules.users.Role;

/** Acceso a la identidad del usuario autenticado a partir de los claims del JWT. */
@Component
public class CurrentUser {

    private Jwt jwt() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Jwt jwt)) {
            throw ApiException.unauthorized("Sesión no válida");
        }
        return jwt;
    }

    public Long id() {
        return Long.valueOf(jwt().getSubject());
    }

    public Long businessId() {
        Object bid = jwt().getClaims().get(JwtService.CLAIM_BUSINESS);
        return ((Number) bid).longValue();
    }

    public Role role() {
        return Role.valueOf(jwt().getClaimAsString(JwtService.CLAIM_ROLE));
    }

    public boolean isAdmin() {
        return role() == Role.ADMIN;
    }
}
