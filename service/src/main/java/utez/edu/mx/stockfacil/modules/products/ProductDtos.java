package utez.edu.mx.stockfacil.modules.products;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public final class ProductDtos {
    private ProductDtos() {
    }

    /** purchasePrice es null para empleados: el costo es información sensible del negocio. */
    public record ProductResponse(Long id, String sku, String name, String description, Long categoryId,
                                  String categoryName, BigDecimal purchasePrice, BigDecimal salePrice, int stock,
                                  int minStock, boolean active, boolean lowStock) {
        public static ProductResponse of(Product p, boolean includeCost) {
            return new ProductResponse(p.getId(), p.getSku(), p.getName(), p.getDescription(),
                    p.getCategory() == null ? null : p.getCategory().getId(),
                    p.getCategory() == null ? null : p.getCategory().getName(),
                    includeCost ? p.getPurchasePrice() : null, p.getSalePrice(), p.getStock(), p.getMinStock(),
                    p.isActive(), p.isLowStock());
        }
    }

    public record ProductRequest(
            @NotBlank(message = "El SKU es obligatorio") @Size(max = 40, message = "Máximo 40 caracteres")
            @Pattern(regexp = "^[A-Za-z0-9._\\-]+$", message = "El SKU solo admite letras, números, punto, guion y guion bajo") String sku,
            @NotBlank(message = "El nombre es obligatorio") @Size(max = 150, message = "Máximo 150 caracteres") String name,
            @Size(max = 500, message = "Máximo 500 caracteres") String description,
            Long categoryId,
            @NotNull(message = "El precio de compra es obligatorio") @DecimalMin(value = "0.00", message = "No puede ser negativo")
            @Digits(integer = 10, fraction = 2, message = "Máximo 2 decimales") BigDecimal purchasePrice,
            @NotNull(message = "El precio de venta es obligatorio") @DecimalMin(value = "0.00", message = "No puede ser negativo")
            @Digits(integer = 10, fraction = 2, message = "Máximo 2 decimales") BigDecimal salePrice,
            @NotNull(message = "El stock mínimo es obligatorio") @Min(value = 0, message = "No puede ser negativo")
            @Max(value = 1_000_000, message = "Valor demasiado grande") Integer minStock,
            /* Solo se usa al crear: genera un movimiento INITIAL. */
            @Min(value = 0, message = "No puede ser negativo") @Max(value = 1_000_000, message = "Valor demasiado grande") Integer initialStock) {
    }

    public record StatusRequest(@NotNull(message = "El estado es obligatorio") Boolean active) {
    }
}
