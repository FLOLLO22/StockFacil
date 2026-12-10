package utez.edu.mx.stockfacil.modules.inventory;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import utez.edu.mx.stockfacil.kernel.ApiResponse;
import utez.edu.mx.stockfacil.kernel.PageResponse;
import utez.edu.mx.stockfacil.modules.inventory.InventoryService.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
public class InventoryController {
    private final InventoryService service;

    @PostMapping("/entries")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<MovementResponse>> entry(@Valid @RequestBody EntryRequest req) {
        return ApiResponse.created(service.registerEntry(req));
    }

    @PostMapping("/exits")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<MovementResponse>> exit(@Valid @RequestBody ExitRequest req) {
        return ApiResponse.created(service.registerExit(req));
    }

    /** Historial consultable por ambos roles (criterio de aceptación 7). */
    @GetMapping("/movements")
    public ResponseEntity<ApiResponse<PageResponse<MovementResponse>>> movements(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) MovementType type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return ApiResponse.ok(service.search(productId, type, from, to, page, size));
    }
}
