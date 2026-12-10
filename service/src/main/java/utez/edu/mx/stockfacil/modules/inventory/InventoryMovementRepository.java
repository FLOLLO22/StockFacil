package utez.edu.mx.stockfacil.modules.inventory;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface InventoryMovementRepository extends JpaRepository<InventoryMovement, Long> {
    @EntityGraph(attributePaths = {"product", "user", "supplier", "sale"})
    @Query("""
            select m from InventoryMovement m where m.businessId = :bid
              and (:productId is null or m.product.id = :productId)
              and (:type is null or m.type = :type)
              and (:from is null or m.createdAt >= :from)
              and (:to is null or m.createdAt < :to)
            """)
    Page<InventoryMovement> search(@Param("bid") Long bid, @Param("productId") Long productId,
                                   @Param("type") MovementType type, @Param("from") Instant from,
                                   @Param("to") Instant to, Pageable pageable);
}
