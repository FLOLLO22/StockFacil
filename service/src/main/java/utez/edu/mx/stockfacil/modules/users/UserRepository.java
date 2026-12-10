package utez.edu.mx.stockfacil.modules.users;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    @Query("select u from User u join fetch u.business where lower(u.email) = lower(:email)")
    Optional<User> findByEmailWithBusiness(@Param("email") String email);

    boolean existsByEmailIgnoreCase(String email);

    Optional<User> findByIdAndBusinessId(Long id, Long businessId);

    Page<User> findByBusinessId(Long businessId, Pageable pageable);

    long countByBusinessIdAndRoleAndActiveTrue(Long businessId, Role role);
}
