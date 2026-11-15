package com.lionsun.cobranzas.entity;
import jakarta.persistence.*;
import java.time.LocalDate;
import lombok.*;
import org.hibernate.annotations.Immutable;
@Entity @Table(name="reversion_pago",schema="dbo") @Immutable @Getter @Setter @NoArgsConstructor
public class ReversionPago {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Integer id;
 @Column(name="pago_id",nullable=false,updatable=false) private Integer pagoId;
 @Column(name="operacion_id",nullable=false,updatable=false) private Integer operacionId;
 @Column(name="fecha_efectiva",nullable=false,updatable=false) private LocalDate fechaEfectiva;
}
