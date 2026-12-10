package utez.edu.mx.stockfacil.modules.suppliers;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SupplierRepository extends JpaRepository<Supplier, Long> {
    @Query("""
            select s from Supplier s where s.businessId = :bid
              and (:q is null or lower(s.name) like :q or lower(s.contactName) like :q)
              and (:active is null or s.active = :active)
            """)
    Page<Supplier> search(@Param("bid") Long bid, @Param("q") String q, @Param("active") Boolean active, Pageable pageable);

    Optional<Supplier> findByIdAndBusinessId(Long id, Long businessId);

    boolean existsByBusinessIdAndNameIgnoreCase(Long businessId, String name);

    boolean existsByBusinessIdAndNameIgnoreCaseAndIdNot(Long businessId, String name, Long id);
}
