package utez.edu.mx.stockfacil.modules.products;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import utez.edu.mx.stockfacil.kernel.BaseEntity;
import utez.edu.mx.stockfacil.modules.categories.Category;

import java.math.BigDecimal;

/**
 * La existencia ({@code stock}) no tiene setter público: solo cambia mediante
 * {@link #applyStockChange(int)}, que invoca el servicio de inventario dentro de una transacción con bloqueo.
 */
@Entity
@Table(name = "products")
@Getter
@Setter
@NoArgsConstructor
public class Product extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "business_id", nullable = false)
    private Long businessId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @Column(nullable = false, length = 40)
    private String sku;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(name = "purchase_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal purchasePrice = BigDecimal.ZERO;

    @Column(name = "sale_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal salePrice;

    @Setter(AccessLevel.NONE)
    @Column(nullable = false)
    private int stock;

    @Column(name = "min_stock", nullable = false)
    private int minStock;

    @Column(nullable = false)
    private boolean active = true;

    /** Aplica un cambio de existencia y devuelve el valor anterior. Nunca permite negativos. */
    public int applyStockChange(int delta) {
        int before = stock;
        int after = before + delta;
        if (after < 0) {
            throw new IllegalStateException("La existencia no puede ser negativa");
        }
        stock = after;
        return before;
    }

    public boolean isLowStock() {
        return active && stock <= minStock;
    }
}
