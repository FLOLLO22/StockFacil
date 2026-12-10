package utez.edu.mx.stockfacil.modules.sales;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class SaleDtos {
    private SaleDtos() {
    }

    /** El cliente solo envía producto y cantidad; precios y totales se calculan en el servidor. */
    public record SaleItemRequest(
            @NotNull(message = "Producto obligatorio") Long productId,
            @NotNull(message = "Cantidad obligatoria") @Min(value = 1, message = "La cantidad debe ser mayor a 0")
            @Max(value = 100_000, message = "Cantidad demasiado grande") Integer quantity) {
    }

    public record SaleRequest(
            @NotEmpty(message = "Agrega al menos un producto") @Size(max = 100, message = "Máximo 100 renglones por venta")
            List<@Valid SaleItemRequest> items) {
    }

    public record SaleSummary(Long id, Long folio, String userName, int itemCount, BigDecimal total, Instant createdAt) {
        static SaleSummary of(Sale s) {
            return new SaleSummary(s.getId(), s.getFolio(), s.getUser().getName(), s.getItemCount(), s.getTotal(), s.getCreatedAt());
        }
    }

    public record SaleItemResponse(Long productId, String productName, String productSku, int quantity,
                                   BigDecimal unitPrice, BigDecimal lineTotal) {
    }

    public record SaleDetail(Long id, Long folio, String userName, int itemCount, BigDecimal subtotal,
                             BigDecimal total, Instant createdAt, List<SaleItemResponse> items) {
        static SaleDetail of(Sale s) {
            return new SaleDetail(s.getId(), s.getFolio(), s.getUser().getName(), s.getItemCount(), s.getSubtotal(),
                    s.getTotal(), s.getCreatedAt(), s.getItems().stream().map(i -> new SaleItemResponse(
                    i.getProduct().getId(), i.getProductName(), i.getProductSku(), i.getQuantity(),
                    i.getUnitPrice(), i.getLineTotal())).toList());
        }
    }
}
