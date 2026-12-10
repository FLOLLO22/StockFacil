package utez.edu.mx.stockfacil.modules.users;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import utez.edu.mx.stockfacil.kernel.ApiException;
import utez.edu.mx.stockfacil.kernel.PageResponse;
import utez.edu.mx.stockfacil.kernel.Pages;
import utez.edu.mx.stockfacil.modules.auth.AuthService;
import utez.edu.mx.stockfacil.modules.business.BusinessRepository;
import utez.edu.mx.stockfacil.modules.users.UserDtos.*;
import utez.edu.mx.stockfacil.security.CurrentUser;

@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository users;
    private final BusinessRepository businesses;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUser currentUser;
    private final AuthService authService;

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(Integer page, Integer size) {
        return PageResponse.of(users.findByBusinessId(currentUser.businessId(),
                Pages.of(page, size, Sort.by("name"))), UserResponse::of);
    }

    @Transactional
    public UserResponse create(CreateUserRequest req) {
        String email = req.email().trim().toLowerCase();
        if (users.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("Ya existe una cuenta con ese correo");
        }
        User u = new User();
        u.setBusiness(businesses.getReferenceById(currentUser.businessId()));
        u.setName(req.name().trim());
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode(req.password()));
        u.setRole(req.role());
        return UserResponse.of(users.save(u));
    }

    @Transactional
    public UserResponse update(Long id, UpdateUserRequest req) {
        User u = find(id);
        boolean self = u.getId().equals(currentUser.id());
        if (self && (req.role() != u.getRole() || !req.active())) {
            throw ApiException.badRequest("No puedes cambiar tu propio rol ni desactivar tu propia cuenta");
        }
        boolean losesAdmin = u.getRole() == Role.ADMIN && u.isActive() && (req.role() != Role.ADMIN || !req.active());
        if (losesAdmin && users.countByBusinessIdAndRoleAndActiveTrue(currentUser.businessId(), Role.ADMIN) <= 1) {
            throw ApiException.badRequest("El negocio debe conservar al menos un administrador activo");
        }
        u.setName(req.name().trim());
        u.setRole(req.role());
        if (u.isActive() && !req.active()) {
            authService.revokeAll(u.getId());
        }
        u.setActive(req.active());
        return UserResponse.of(u);
    }

    @Transactional
    public void resetPassword(Long id, ResetPasswordRequest req) {
        User u = find(id);
        u.setPasswordHash(passwordEncoder.encode(req.password()));
        authService.revokeAll(u.getId());
    }

    @Transactional(readOnly = true)
    public UserResponse profile() {
        return UserResponse.of(find(currentUser.id()));
    }

    @Transactional
    public UserResponse updateProfile(ProfileRequest req) {
        User u = find(currentUser.id());
        u.setName(req.name().trim());
        return UserResponse.of(u);
    }

    @Transactional
    public void changePassword(ChangePasswordRequest req) {
        User u = find(currentUser.id());
        if (!passwordEncoder.matches(req.currentPassword(), u.getPasswordHash())) {
            throw ApiException.badRequest("La contraseña actual no es correcta");
        }
        u.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        authService.revokeAll(u.getId());
    }

    private User find(Long id) {
        return users.findByIdAndBusinessId(id, currentUser.businessId())
                .orElseThrow(() -> ApiException.notFound("Usuario no encontrado"));
    }
}
