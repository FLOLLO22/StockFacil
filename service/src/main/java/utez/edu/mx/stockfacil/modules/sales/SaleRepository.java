package utez.edu.mx.stockfacil.modules.sales;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface SaleRepository extends JpaRepository<Sale, Long> {
    @EntityGraph(attributePaths = {"user"})
    @Query("""
            select s from Sale s where s.businessId = :bid
              and (:userId is null or s.user.id = :userId)
              and (:folio is null or s.folio = :folio)
              and (:from is null or s.createdAt >= :from)
              and (:to is null or s.createdAt < :to)
            """)
    Page<Sale> search(@Param("bid") Long bid, @Param("userId") Long userId, @Param("folio") Long folio,
                      @Param("from") Instant from, @Param("to") Instant to, Pageable pageable);

    @Query("select s from Sale s join fetch s.user left join fetch s.items where s.id = :id and s.businessId = :bid")
    Optional<Sale> findDetail(@Param("id") Long id, @Param("bid") Long bid);

    interface SalePoint {
        Instant getCreatedAt();

        BigDecimal getTotal();
    }

    @Query("select s.createdAt as createdAt, s.total as total from Sale s where s.businessId = :bid and s.createdAt >= :from and s.createdAt < :to")
    List<SalePoint> pointsBetween(@Param("bid") Long bid, @Param("from") Instant from, @Param("to") Instant to);

    interface TopProduct {
        Long getProductId();

        String getName();

        String getSku();

        Long getQuantity();

        BigDecimal getTotal();
    }

    @Query("""
            select i.product.id as productId, i.product.name as name, i.product.sku as sku,
                   sum(i.quantity) as quantity, sum(i.lineTotal) as total
            from SaleItem i where i.sale.businessId = :bid and i.sale.createdAt >= :from and i.sale.createdAt < :to
            group by i.product.id, i.product.name, i.product.sku
            order by sum(i.quantity) desc
            """)
    List<TopProduct> topProducts(@Param("bid") Long bid, @Param("from") Instant from, @Param("to") Instant to, Pageable limit);
}
