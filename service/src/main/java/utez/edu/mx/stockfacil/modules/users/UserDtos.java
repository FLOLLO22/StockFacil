package utez.edu.mx.stockfacil.modules.users;

import jakarta.validation.constraints.*;
import utez.edu.mx.stockfacil.modules.auth.AuthDtos;

public final class UserDtos {
    private UserDtos() {
    }

    public record UserResponse(Long id, String name, String email, String role, boolean active) {
        public static UserResponse of(User u) {
            return new UserResponse(u.getId(), u.getName(), u.getEmail(), u.getRole().name(), u.isActive());
        }
    }

    public record CreateUserRequest(
            @NotBlank(message = "El nombre es obligatorio") @Size(max = 120, message = "Máximo 120 caracteres") String name,
            @NotBlank(message = "El correo es obligatorio") @Email(message = "Correo inválido") @Size(max = 160) String email,
            @NotBlank(message = "La contraseña es obligatoria") @Pattern(regexp = AuthDtos.PASSWORD_REGEX, message = AuthDtos.PASSWORD_MESSAGE) String password,
            @NotNull(message = "El rol es obligatorio") Role role) {
    }

    public record UpdateUserRequest(
            @NotBlank(message = "El nombre es obligatorio") @Size(max = 120, message = "Máximo 120 caracteres") String name,
            @NotNull(message = "El rol es obligatorio") Role role,
            @NotNull(message = "El estado es obligatorio") Boolean active) {
    }

    public record ResetPasswordRequest(
            @NotBlank(message = "La contraseña es obligatoria") @Pattern(regexp = AuthDtos.PASSWORD_REGEX, message = AuthDtos.PASSWORD_MESSAGE) String password) {
    }

    public record ProfileRequest(
            @NotBlank(message = "El nombre es obligatorio") @Size(max = 120, message = "Máximo 120 caracteres") String name) {
    }

    public record ChangePasswordRequest(
            @NotBlank(message = "Escribe tu contraseña actual") String currentPassword,
            @NotBlank(message = "La contraseña nueva es obligatoria") @Pattern(regexp = AuthDtos.PASSWORD_REGEX, message = AuthDtos.PASSWORD_MESSAGE) String newPassword) {
    }
}
