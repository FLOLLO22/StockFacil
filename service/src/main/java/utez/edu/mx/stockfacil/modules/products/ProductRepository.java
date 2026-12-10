package utez.edu.mx.stockfacil.modules.products;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    @Query(value = """
            select p from Product p left join fetch p.category c
            where p.businessId = :bid
              and (:q is null or lower(p.name) like :q or lower(p.sku) like :q)
              and (:categoryId is null or c.id = :categoryId)
              and (:active is null or p.active = :active)
              and (:lowStock = false or (p.active = true and p.stock <= p.minStock))
            """,
            countQuery = """
            select count(p) from Product p left join p.category c
            where p.businessId = :bid
              and (:q is null or lower(p.name) like :q or lower(p.sku) like :q)
              and (:categoryId is null or c.id = :categoryId)
              and (:active is null or p.active = :active)
              and (:lowStock = false or (p.active = true and p.stock <= p.minStock))
            """)
    Page<Product> search(@Param("bid") Long bid, @Param("q") String q, @Param("categoryId") Long categoryId,
                         @Param("active") Boolean active, @Param("lowStock") boolean lowStock, Pageable pageable);

    @Query("select p from Product p left join fetch p.category where p.id = :id and p.businessId = :bid")
    Optional<Product> findForBusiness(@Param("id") Long id, @Param("bid") Long bid);

    /** Bloquea las filas en orden de id para evitar interbloqueos entre ventas concurrentes. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.businessId = :bid and p.id in :ids order by p.id")
    List<Product> lockForUpdate(@Param("bid") Long bid, @Param("ids") Collection<Long> ids);

    boolean existsByBusinessIdAndSkuIgnoreCase(Long businessId, String sku);

    boolean existsByBusinessIdAndSkuIgnoreCaseAndIdNot(Long businessId, String sku, Long id);

    long countByBusinessIdAndActiveTrue(Long businessId);

    @Query("select count(p) from Product p where p.businessId = :bid and p.active = true and p.stock <= p.minStock")
    long countLowStock(@Param("bid") Long bid);
}
