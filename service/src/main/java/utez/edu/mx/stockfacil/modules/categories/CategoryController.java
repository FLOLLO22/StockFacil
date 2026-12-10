package utez.edu.mx.stockfacil.modules.categories;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import utez.edu.mx.stockfacil.kernel.ApiException;
import utez.edu.mx.stockfacil.kernel.ApiResponse;
import utez.edu.mx.stockfacil.security.CurrentUser;

import java.util.List;

/** Catálogo corto por negocio: se devuelve completo (sin paginar). */
@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {
    private final CategoryRepository repository;
    private final CurrentUser currentUser;

    public record CategoryResponse(Long id, String name, boolean active) {
        static CategoryResponse of(Category c) {
            return new CategoryResponse(c.getId(), c.getName(), c.isActive());
        }
    }

    public record CategoryRequest(@NotBlank(message = "El nombre es obligatorio")
                                  @Size(max = 80, message = "Máximo 80 caracteres") String name) {
    }

    public record StatusRequest(@NotNull(message = "El estado es obligatorio") Boolean active) {
    }

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<CategoryResponse>>> list(@RequestParam(defaultValue = "false") boolean onlyActive) {
        Long bid = currentUser.businessId();
        List<Category> list = onlyActive ? repository.findByBusinessIdAndActiveTrue(bid, Sort.by("name"))
                : repository.findByBusinessId(bid, Sort.by("name"));
        return ApiResponse.ok(list.stream().map(CategoryResponse::of).toList());
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<ApiResponse<CategoryResponse>> create(@Valid @RequestBody CategoryRequest req) {
        Long bid = currentUser.businessId();
        String name = req.name().trim();
        if (repository.existsByBusinessIdAndNameIgnoreCase(bid, name)) {
            throw ApiException.conflict("Ya existe una categoría con ese nombre");
        }
        Category c = new Category();
        c.setBusinessId(bid);
        c.setName(name);
        return ApiResponse.created(CategoryResponse.of(repository.save(c)));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<ApiResponse<CategoryResponse>> update(@PathVariable Long id, @Valid @RequestBody CategoryRequest req) {
        Category c = find(id);
        String name = req.name().trim();
        if (repository.existsByBusinessIdAndNameIgnoreCaseAndIdNot(c.getBusinessId(), name, id)) {
            throw ApiException.conflict("Ya existe una categoría con ese nombre");
        }
        c.setName(name);
        return ApiResponse.ok(CategoryResponse.of(c));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<ApiResponse<CategoryResponse>> status(@PathVariable Long id, @Valid @RequestBody StatusRequest req) {
        Category c = find(id);
        c.setActive(req.active());
        return ApiResponse.ok(CategoryResponse.of(c));
    }

    private Category find(Long id) {
        return repository.findByIdAndBusinessId(id, currentUser.businessId())
                .orElseThrow(() -> ApiException.notFound("Categoría no encontrada"));
    }
}
