package com.lionsun.guias.entity;
import com.lionsun.clientes.entity.Cliente;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.*;
import org.hibernate.annotations.Immutable;
@Entity @Table(name="ajuste",schema="dbo") @Immutable @Getter @Setter @NoArgsConstructor
public class Ajuste {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Integer id;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="venta_id",nullable=false,updatable=false) private Venta venta;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="cliente_id",nullable=false,updatable=false) private Cliente cliente;
 @Column(name="operacion_id",nullable=false,updatable=false) private Integer operacionId;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=30,updatable=false) private TipoAjuste tipo;
 @Column(nullable=false,precision=19,scale=2,updatable=false) private BigDecimal monto;
 @Column(name="fecha_efectiva",nullable=false,updatable=false) private LocalDate fechaEfectiva;
 @Column(nullable=false,updatable=false) private Integer secuencia;
}
