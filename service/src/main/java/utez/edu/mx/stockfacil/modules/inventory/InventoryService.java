package utez.edu.mx.stockfacil.modules.inventory;

import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import utez.edu.mx.stockfacil.kernel.ApiException;
import utez.edu.mx.stockfacil.kernel.DateRange;
import utez.edu.mx.stockfacil.kernel.PageResponse;
import utez.edu.mx.stockfacil.kernel.Pages;
import utez.edu.mx.stockfacil.modules.products.Product;
import utez.edu.mx.stockfacil.modules.products.ProductRepository;
import utez.edu.mx.stockfacil.modules.sales.Sale;
import utez.edu.mx.stockfacil.modules.suppliers.Supplier;
import utez.edu.mx.stockfacil.modules.suppliers.SupplierRepository;
import utez.edu.mx.stockfacil.modules.users.UserRepository;
import utez.edu.mx.stockfacil.security.CurrentUser;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Único punto que modifica existencias. Toda operación bloquea la fila del producto
 * (SELECT ... FOR UPDATE) y deja un movimiento con existencia anterior y posterior.
 */
@Service
@RequiredArgsConstructor
public class InventoryService {
    private final ProductRepository products;
    private final SupplierRepository suppliers;
    private final UserRepository users;
    private final InventoryMovementRepository movements;
    private final CurrentUser currentUser;
    private final DateRange dateRange;

    public record EntryRequest(
            @NotNull(message = "Selecciona un producto") Long productId,
            @NotNull(message = "La cantidad es obligatoria") @Min(value = 1, message = "La cantidad debe ser mayor a 0")
            @Max(value = 1_000_000, message = "Cantidad demasiado grande") Integer quantity,
            Long supplierId,
            @DecimalMin(value = "0.00", message = "No puede ser negativo") @Digits(integer = 10, fraction = 2, message = "Máximo 2 decimales") BigDecimal unitCost,
            @Size(max = 255, message = "Máximo 255 caracteres") String reason) {
    }

    public record ExitRequest(
            @NotNull(message = "Selecciona un producto") Long productId,
            @NotNull(message = "La cantidad es obligatoria") @Min(value = 1, message = "La cantidad debe ser mayor a 0")
            @Max(value = 1_000_000, message = "Cantidad demasiado grande") Integer quantity,
            @NotBlank(message = "Indica el motivo de la salida") @Size(max = 255, message = "Máximo 255 caracteres") String reason) {
    }

    public record MovementResponse(Long id, Long productId, String productName, String productSku, String type,
                                   int quantity, int stockBefore, int stockAfter, String reason, BigDecimal unitCost,
                                   Long supplierId, String supplierName, Long saleId, Long saleFolio,
                                   String userName, Instant createdAt) {
        static MovementResponse of(InventoryMovement m) {
            return new MovementResponse(m.getId(), m.getProduct().getId(), m.getProduct().getName(),
                    m.getProduct().getSku(), m.getType().name(), m.getQuantity(), m.getStockBefore(),
                    m.getStockAfter(), m.getReason(), m.getUnitCost(),
                    m.getSupplier() == null ? null : m.getSupplier().getId(),
                    m.getSupplier() == null ? null : m.getSupplier().getName(),
                    m.getSale() == null ? null : m.getSale().getId(),
                    m.getSale() == null ? null : m.getSale().getFolio(),
                    m.getUser().getName(), m.getCreatedAt());
        }
    }

    @Transactional
    public MovementResponse registerEntry(EntryRequest req) {
        Long bid = currentUser.businessId();
        Product p = lockOne(bid, req.productId());
        if (!p.isActive()) {
            throw ApiException.badRequest("El producto está desactivado");
        }
        Supplier supplier = null;
        if (req.supplierId() != null) {
            supplier = suppliers.findByIdAndBusinessId(req.supplierId(), bid)
                    .orElseThrow(() -> ApiException.badRequest("El proveedor seleccionado no existe"));
            if (!supplier.isActive()) {
                throw ApiException.badRequest("El proveedor está desactivado");
            }
        }
        String reason = req.reason() == null || req.reason().isBlank() ? "Entrada por compra" : req.reason().trim();
        InventoryMovement m = record(p, MovementType.ENTRY, req.quantity(), reason, null);
        m.setSupplier(supplier);
        m.setUnitCost(req.unitCost());
        return MovementResponse.of(movements.save(m));
    }

    @Transactional
    public MovementResponse registerExit(ExitRequest req) {
        Product p = lockOne(currentUser.businessId(), req.productId());
        if (p.getStock() < req.quantity()) {
            throw ApiException.conflict("Existencia insuficiente: hay " + p.getStock() + " unidades de " + p.getName());
        }
        InventoryMovement m = record(p, MovementType.EXIT, -req.quantity(), req.reason().trim(), null);
        return MovementResponse.of(movements.save(m));
    }

    /** Llamado al crear un producto con existencia inicial (el producto ya está en la transacción). */
    @Transactional
    public void registerInitialStock(Product p, int quantity) {
        movements.save(record(p, MovementType.INITIAL, quantity, "Existencia inicial", null));
    }

    /** Llamado por el servicio de ventas con el producto ya bloqueado. */
    @Transactional
    public void registerSale(Product p, int quantity, Sale sale) {
        if (p.getStock() < quantity) {
            throw ApiException.conflict("Existencia insuficiente: hay " + p.getStock() + " unidades de " + p.getName());
        }
        movements.save(record(p, MovementType.SALE, -quantity, "Venta folio " + sale.getFolio(), sale));
    }

    @Transactional(readOnly = true)
    public PageResponse<MovementResponse> search(Long productId, MovementType type, LocalDate from, LocalDate to,
                                                 Integer page, Integer size) {
        DateRange.Range r = dateRange.optional(from, to);
        return PageResponse.of(movements.search(currentUser.businessId(), productId, type, r.from(), r.to(),
                Pages.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"))), MovementResponse::of);
    }

    private InventoryMovement record(Product p, MovementType type, int delta, String reason, Sale sale) {
        int before = p.applyStockChange(delta);
        InventoryMovement m = new InventoryMovement();
        m.setBusinessId(p.getBusinessId());
        m.setProduct(p);
        m.setType(type);
        m.setQuantity(Math.abs(delta));
        m.setStockBefore(before);
        m.setStockAfter(p.getStock());
        m.setReason(reason);
        m.setSale(sale);
        m.setUser(users.getReferenceById(currentUser.id()));
        return m;
    }

    private Product lockOne(Long bid, Long productId) {
        List<Product> locked = products.lockForUpdate(bid, List.of(productId));
        if (locked.isEmpty()) {
            throw ApiException.notFound("Producto no encontrado");
        }
        return locked.getFirst();
    }
}
