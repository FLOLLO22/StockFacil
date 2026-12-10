package utez.edu.mx.stockfacil.modules.business;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import utez.edu.mx.stockfacil.kernel.BaseEntity;

@Entity
@Table(name = "businesses")
@Getter
@Setter
@NoArgsConstructor
public class Business extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    /** Consecutivo de folios de venta; se incrementa con bloqueo de fila. */
    @Column(name = "sale_sequence", nullable = false)
    private long saleSequence;

    public Business(String name) {
        this.name = name;
    }
}
