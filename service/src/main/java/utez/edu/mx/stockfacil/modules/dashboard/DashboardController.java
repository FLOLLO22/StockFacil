package utez.edu.mx.stockfacil.modules.dashboard;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import utez.edu.mx.stockfacil.kernel.ApiResponse;
import utez.edu.mx.stockfacil.kernel.DateRange;
import utez.edu.mx.stockfacil.modules.products.ProductDtos.ProductResponse;
import utez.edu.mx.stockfacil.modules.products.ProductRepository;
import utez.edu.mx.stockfacil.modules.sales.SaleRepository;
import utez.edu.mx.stockfacil.security.CurrentUser;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

/** Indicadores calculados solo con datos reales; si no hay ventas, las series quedan en cero. */
@RestController
@RequestMapping("/api/dashboard")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class DashboardController {
    private final ProductRepository products;
    private final SaleRepository sales;
    private final CurrentUser currentUser;
    private final DateRange dateRange;

    public record Totals(long count, BigDecimal total) {
    }

    public record DailyPoint(LocalDate date, long count, BigDecimal total) {
    }

    public record TopProductResponse(Long productId, String name, String sku, long quantity, BigDecimal total) {
    }

    public record Summary(LocalDate from, LocalDate to, long activeProducts, long lowStockCount,
                          List<ProductResponse> lowStockProducts, Totals today, Totals period,
                          List<DailyPoint> daily, List<TopProductResponse> topProducts) {
    }

    @GetMapping("/summary")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<Summary>> summary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        Long bid = currentUser.businessId();
        LocalDate today = dateRange.today();
        LocalDate end = to == null ? today : to;
        LocalDate start = from == null ? end.minusDays(29) : from;
        DateRange.Range range = dateRange.required(start, end);

        List<ProductResponse> low = products.search(bid, null, null, true, true,
                        PageRequest.of(0, 10, Sort.by("stock").ascending().and(Sort.by("name"))))
                .map(p -> ProductResponse.of(p, true)).getContent();

        DateRange.Range todayRange = dateRange.required(today, today);
        Totals todayTotals = totals(sales.pointsBetween(bid, todayRange.from(), todayRange.to()));

        List<SaleRepository.SalePoint> points = sales.pointsBetween(bid, range.from(), range.to());
        Map<LocalDate, long[]> counts = new TreeMap<>();
        Map<LocalDate, BigDecimal> sums = new TreeMap<>();
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            counts.put(d, new long[]{0});
            sums.put(d, BigDecimal.ZERO);
        }
        for (SaleRepository.SalePoint p : points) {
            LocalDate d = p.getCreatedAt().atZone(dateRange.zone()).toLocalDate();
            counts.get(d)[0]++;
            sums.merge(d, p.getTotal(), BigDecimal::add);
        }
        List<DailyPoint> daily = counts.keySet().stream()
                .map(d -> new DailyPoint(d, counts.get(d)[0], sums.get(d))).toList();

        List<TopProductResponse> top = sales.topProducts(bid, range.from(), range.to(), PageRequest.of(0, 5)).stream()
                .map(t -> new TopProductResponse(t.getProductId(), t.getName(), t.getSku(), t.getQuantity(), t.getTotal()))
                .toList();

        return ApiResponse.ok(new Summary(start, end, products.countByBusinessIdAndActiveTrue(bid),
                products.countLowStock(bid), low, todayTotals, totals(points), daily, top));
    }

    private static Totals totals(List<SaleRepository.SalePoint> points) {
        BigDecimal sum = points.stream().map(SaleRepository.SalePoint::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Totals(points.size(), sum);
    }
}
