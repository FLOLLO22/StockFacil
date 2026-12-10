package utez.edu.mx.stockfacil.modules.sales;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import utez.edu.mx.stockfacil.kernel.ApiResponse;
import utez.edu.mx.stockfacil.kernel.PageResponse;
import utez.edu.mx.stockfacil.modules.sales.SaleDtos.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/sales")
@RequiredArgsConstructor
public class SaleController {
    private final SaleService service;

    @PostMapping
    public ResponseEntity<ApiResponse<SaleDetail>> create(@Valid @RequestBody SaleRequest req) {
        return ApiResponse.created(service.create(req));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<SaleSummary>>> search(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Long folio,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return ApiResponse.ok(service.search(from, to, userId, folio, page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<SaleDetail>> get(@PathVariable Long id) {
        return ApiResponse.ok(service.get(id));
    }
}
