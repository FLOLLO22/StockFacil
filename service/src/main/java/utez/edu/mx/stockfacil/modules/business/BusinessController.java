package utez.edu.mx.stockfacil.modules.business;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import utez.edu.mx.stockfacil.kernel.ApiException;
import utez.edu.mx.stockfacil.kernel.ApiResponse;
import utez.edu.mx.stockfacil.security.CurrentUser;

@RestController
@RequestMapping("/api/business")
@RequiredArgsConstructor
public class BusinessController {
    private final BusinessRepository repository;
    private final CurrentUser currentUser;

    public record BusinessResponse(Long id, String name) {
    }

    public record BusinessRequest(@NotBlank(message = "El nombre es obligatorio")
                                  @Size(max = 120, message = "Máximo 120 caracteres") String name) {
    }

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<BusinessResponse>> get() {
        Business b = find();
        return ApiResponse.ok(new BusinessResponse(b.getId(), b.getName()));
    }

    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<ApiResponse<BusinessResponse>> update(@Valid @RequestBody BusinessRequest req) {
        Business b = find();
        b.setName(req.name().trim());
        return ApiResponse.ok(new BusinessResponse(b.getId(), b.getName()));
    }

    private Business find() {
        return repository.findById(currentUser.businessId())
                .orElseThrow(() -> ApiException.notFound("Negocio no encontrado"));
    }
}
