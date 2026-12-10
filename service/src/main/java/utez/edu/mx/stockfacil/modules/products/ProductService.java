package utez.edu.mx.stockfacil.modules.products;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import utez.edu.mx.stockfacil.kernel.ApiException;
import utez.edu.mx.stockfacil.kernel.PageResponse;
import utez.edu.mx.stockfacil.kernel.Pages;
import utez.edu.mx.stockfacil.modules.categories.Category;
import utez.edu.mx.stockfacil.modules.categories.CategoryRepository;
import utez.edu.mx.stockfacil.modules.inventory.InventoryService;
import utez.edu.mx.stockfacil.modules.products.ProductDtos.*;
import utez.edu.mx.stockfacil.security.CurrentUser;

@Service
@RequiredArgsConstructor
public class ProductService {
    private final ProductRepository products;
    private final CategoryRepository categories;
    private final InventoryService inventoryService;
    private final CurrentUser currentUser;

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> search(String q, Long categoryId, String status, boolean lowStock,
                                                Integer page, Integer size, String sort) {
        String like = q == null || q.isBlank() ? null : "%" + q.trim().toLowerCase() + "%";
        Boolean active = switch (status == null ? "active" : status) {
            case "all" -> null;
            case "inactive" -> false;
            default -> true;
        };
        Sort s = switch (sort == null ? "name" : sort) {
            case "stock" -> Sort.by("stock").ascending().and(Sort.by("name"));
            case "sku" -> Sort.by("sku");
            default -> Sort.by("name");
        };
        boolean admin = currentUser.isAdmin();
        return PageResponse.of(products.search(currentUser.businessId(), like, categoryId, active, lowStock,
                Pages.of(page, size, s)), p -> ProductResponse.of(p, admin));
    }

    @Transactional(readOnly = true)
    public ProductResponse get(Long id) {
        return ProductResponse.of(find(id), currentUser.isAdmin());
    }

    @Transactional
    public ProductResponse create(ProductRequest req) {
        Long bid = currentUser.businessId();
        String sku = req.sku().trim().toUpperCase();
        if (products.existsByBusinessIdAndSkuIgnoreCase(bid, sku)) {
            throw ApiException.conflict("Ya existe un producto con el SKU " + sku);
        }
        Product p = new Product();
        p.setBusinessId(bid);
        apply(p, req, sku);
        products.save(p);
        int initial = req.initialStock() == null ? 0 : req.initialStock();
        if (initial > 0) {
            inventoryService.registerInitialStock(p, initial);
        }
        return ProductResponse.of(p, true);
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest req) {
        Product p = find(id);
        String sku = req.sku().trim().toUpperCase();
        if (products.existsByBusinessIdAndSkuIgnoreCaseAndIdNot(p.getBusinessId(), sku, id)) {
            throw ApiException.conflict("Ya existe un producto con el SKU " + sku);
        }
        apply(p, req, sku);
        return ProductResponse.of(p, true);
    }

    @Transactional
    public ProductResponse setStatus(Long id, boolean active) {
        Product p = find(id);
        p.setActive(active);
        return ProductResponse.of(p, true);
    }

    private void apply(Product p, ProductRequest req, String sku) {
        p.setSku(sku);
        p.setName(req.name().trim());
        p.setDescription(req.description() == null || req.description().isBlank() ? null : req.description().trim());
        p.setPurchasePrice(req.purchasePrice());
        p.setSalePrice(req.salePrice());
        p.setMinStock(req.minStock());
        if (req.categoryId() == null) {
            p.setCategory(null);
        } else {
            Category c = categories.findByIdAndBusinessId(req.categoryId(), p.getBusinessId())
                    .orElseThrow(() -> ApiException.badRequest("La categoría seleccionada no existe"));
            p.setCategory(c);
        }
    }

    private Product find(Long id) {
        return products.findForBusiness(id, currentUser.businessId())
                .orElseThrow(() -> ApiException.notFound("Producto no encontrado"));
    }
}
