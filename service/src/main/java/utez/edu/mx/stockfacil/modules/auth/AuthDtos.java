package utez.edu.mx.stockfacil.modules.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() {
    }

    public static final String PASSWORD_REGEX = "^(?=.*[A-Za-z])(?=.*\\d).{8,72}$";
    public static final String PASSWORD_MESSAGE = "La contraseña debe tener entre 8 y 72 caracteres e incluir letras y números";

    public record LoginRequest(
            @NotBlank(message = "El correo es obligatorio") @Email(message = "Correo inválido") String email,
            @NotBlank(message = "La contraseña es obligatoria") String password) {
    }

    public record RegisterRequest(
            @NotBlank(message = "El nombre del negocio es obligatorio") @Size(max = 120, message = "Máximo 120 caracteres") String businessName,
            @NotBlank(message = "Tu nombre es obligatorio") @Size(max = 120, message = "Máximo 120 caracteres") String name,
            @NotBlank(message = "El correo es obligatorio") @Email(message = "Correo inválido") @Size(max = 160) String email,
            @NotBlank(message = "La contraseña es obligatoria") @Pattern(regexp = PASSWORD_REGEX, message = PASSWORD_MESSAGE) String password) {
    }

    public record SessionUser(Long id, String name, String email, String role, Long businessId, String businessName) {
    }

    public record SessionResponse(String accessToken, long expiresIn, SessionUser user) {
    }
}
