package utez.edu.mx.stockfacil.modules.suppliers;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import utez.edu.mx.stockfacil.kernel.*;
import utez.edu.mx.stockfacil.security.CurrentUser;

/** Proveedores: exclusivo del administrador. */
@RestController
@RequestMapping("/api/suppliers")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class SupplierController {
    private final SupplierRepository repository;
    private final CurrentUser currentUser;

    public record SupplierResponse(Long id, String name, String contactName, String phone, String email,
                                   String notes, boolean active) {
        static SupplierResponse of(Supplier s) {
            return new SupplierResponse(s.getId(), s.getName(), s.getContactName(), s.getPhone(), s.getEmail(),
                    s.getNotes(), s.isActive());
        }
    }

    public record SupplierRequest(
            @NotBlank(message = "El nombre es obligatorio") @Size(max = 150, message = "Máximo 150 caracteres") String name,
            @Size(max = 120, message = "Máximo 120 caracteres") String contactName,
            @Size(max = 30, message = "Máximo 30 caracteres") @Pattern(regexp = "^[0-9+()\\-\\s]*$", message = "Teléfono inválido") String phone,
            @Size(max = 160) @Email(message = "Correo inválido") String email,
            @Size(max = 500, message = "Máximo 500 caracteres") String notes) {
    }

    public record StatusRequest(@NotNull(message = "El estado es obligatorio") Boolean active) {
    }

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PageResponse<SupplierResponse>>> list(@RequestParam(required = false) String q,
                                                                           @RequestParam(required = false) Boolean active,
                                                                           @RequestParam(required = false) Integer page,
                                                                           @RequestParam(required = false) Integer size) {
        String like = q == null || q.isBlank() ? null : "%" + q.trim().toLowerCase() + "%";
        return ApiResponse.ok(PageResponse.of(repository.search(currentUser.businessId(), like, active,
                Pages.of(page, size, Sort.by("name"))), SupplierResponse::of));
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<SupplierResponse>> get(@PathVariable Long id) {
        return ApiResponse.ok(SupplierResponse.of(find(id)));
    }

    @PostMapping
    @Transactional
    public ResponseEntity<ApiResponse<SupplierResponse>> create(@Valid @RequestBody SupplierRequest req) {
        Long bid = currentUser.businessId();
        if (repository.existsByBusinessIdAndNameIgnoreCase(bid, req.name().trim())) {
            throw ApiException.conflict("Ya existe un proveedor con ese nombre");
        }
        Supplier s = new Supplier();
        s.setBusinessId(bid);
        apply(s, req);
        return ApiResponse.created(SupplierResponse.of(repository.save(s)));
    }

    @PutMapping("/{id}")
    @Transactional
    public ResponseEntity<ApiResponse<SupplierResponse>> update(@PathVariable Long id, @Valid @RequestBody SupplierRequest req) {
        Supplier s = find(id);
        if (repository.existsByBusinessIdAndNameIgnoreCaseAndIdNot(s.getBusinessId(), req.name().trim(), id)) {
            throw ApiException.conflict("Ya existe un proveedor con ese nombre");
        }
        apply(s, req);
        return ApiResponse.ok(SupplierResponse.of(s));
    }

    @PatchMapping("/{id}/status")
    @Transactional
    public ResponseEntity<ApiResponse<SupplierResponse>> status(@PathVariable Long id, @Valid @RequestBody StatusRequest req) {
        Supplier s = find(id);
        s.setActive(req.active());
        return ApiResponse.ok(SupplierResponse.of(s));
    }

    private void apply(Supplier s, SupplierRequest req) {
        s.setName(req.name().trim());
        s.setContactName(blankToNull(req.contactName()));
        s.setPhone(blankToNull(req.phone()));
        s.setEmail(blankToNull(req.email()));
        s.setNotes(blankToNull(req.notes()));
    }

    private static String blankToNull(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }

    private Supplier find(Long id) {
        return repository.findByIdAndBusinessId(id, currentUser.businessId())
                .orElseThrow(() -> ApiException.notFound("Proveedor no encontrado"));
    }
}
