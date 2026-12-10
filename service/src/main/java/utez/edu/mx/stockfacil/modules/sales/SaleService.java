package utez.edu.mx.stockfacil.modules.sales;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import utez.edu.mx.stockfacil.kernel.*;
import utez.edu.mx.stockfacil.modules.business.Business;
import utez.edu.mx.stockfacil.modules.business.BusinessRepository;
import utez.edu.mx.stockfacil.modules.inventory.InventoryService;
import utez.edu.mx.stockfacil.modules.products.Product;
import utez.edu.mx.stockfacil.modules.products.ProductRepository;
import utez.edu.mx.stockfacil.modules.sales.SaleDtos.*;
import utez.edu.mx.stockfacil.modules.users.UserRepository;
import utez.edu.mx.stockfacil.security.CurrentUser;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SaleService {
    private final SaleRepository sales;
    private final ProductRepository products;
    private final BusinessRepository businesses;
    private final UserRepository users;
    private final InventoryService inventoryService;
    private final CurrentUser currentUser;
    private final DateRange dateRange;

    /**
     * Flujo transaccional de venta:
     * 1) agrupa renglones por producto; 2) bloquea el negocio (folio consecutivo) y los productos en orden de id;
     * 3) valida activos y existencias; 4) calcula precios/totales con datos del servidor;
     * 5) descuenta existencias generando movimientos SALE. Si algo falla, se revierte todo.
     */
    @Transactional
    public SaleDetail create(SaleRequest req) {
        Long bid = currentUser.businessId();
        Map<Long, Integer> quantities = new TreeMap<>();
        req.items().forEach(i -> quantities.merge(i.productId(), i.quantity(), Integer::sum));

        Business business = businesses.lockById(bid).orElseThrow(() -> ApiException.notFound("Negocio no encontrado"));
        Map<Long, Product> locked = products.lockForUpdate(bid, quantities.keySet()).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));

        List<String> problems = new ArrayList<>();
        for (Map.Entry<Long, Integer> e : quantities.entrySet()) {
            Product p = locked.get(e.getKey());
            if (p == null) {
                problems.add("El producto " + e.getKey() + " no existe");
            } else if (!p.isActive()) {
                problems.add(p.getName() + " está desactivado");
            } else if (p.getStock() < e.getValue()) {
                problems.add(p.getName() + ": solicitaste " + e.getValue() + ", hay " + p.getStock());
            }
        }
        if (!problems.isEmpty()) {
            throw ApiException.conflict("No se pudo registrar la venta. " + String.join("; ", problems));
        }

        business.setSaleSequence(business.getSaleSequence() + 1);
        Sale sale = new Sale();
        sale.setBusinessId(bid);
        sale.setFolio(business.getSaleSequence());
        sale.setUser(users.getReferenceById(currentUser.id()));

        BigDecimal subtotal = BigDecimal.ZERO;
        int count = 0;
        for (Map.Entry<Long, Integer> e : quantities.entrySet()) {
            Product p = locked.get(e.getKey());
            SaleItem item = new SaleItem();
            item.setSale(sale);
            item.setProduct(p);
            item.setProductName(p.getName());
            item.setProductSku(p.getSku());
            item.setQuantity(e.getValue());
            item.setUnitPrice(p.getSalePrice());
            item.setLineTotal(p.getSalePrice().multiply(BigDecimal.valueOf(e.getValue())).setScale(2, RoundingMode.HALF_UP));
            sale.getItems().add(item);
            subtotal = subtotal.add(item.getLineTotal());
            count += e.getValue();
        }
        sale.setSubtotal(subtotal);
        sale.setTotal(subtotal); // Sin impuestos ni descuentos en la v1: los precios ya incluyen IVA.
        sale.setItemCount(count);
        sales.save(sale);

        for (SaleItem item : sale.getItems()) {
            inventoryService.registerSale(item.getProduct(), item.getQuantity(), sale);
        }
        return SaleDetail.of(sale);
    }

    /** El administrador ve todas las ventas; el empleado solo las propias. */
    @Transactional(readOnly = true)
    public PageResponse<SaleSummary> search(LocalDate from, LocalDate to, Long userId, Long folio, Integer page, Integer size) {
        DateRange.Range r = dateRange.optional(from, to);
        Long filterUser = currentUser.isAdmin() ? userId : currentUser.id();
        return PageResponse.of(sales.search(currentUser.businessId(), filterUser, folio, r.from(), r.to(),
                Pages.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"))), SaleSummary::of);
    }

    @Transactional(readOnly = true)
    public SaleDetail get(Long id) {
        Sale s = sales.findDetail(id, currentUser.businessId())
                .orElseThrow(() -> ApiException.notFound("Venta no encontrada"));
        if (!currentUser.isAdmin() && !s.getUser().getId().equals(currentUser.id())) {
            throw ApiException.notFound("Venta no encontrada");
        }
        return SaleDetail.of(s);
    }
}
