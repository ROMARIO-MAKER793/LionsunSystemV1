package com.lionsun.cobranzas.entity;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.math.BigDecimal;
import lombok.*;
import org.hibernate.annotations.Immutable;
@Entity @Table(name="compensacion_aplicacion",schema="dbo") @Immutable @Getter @Setter @NoArgsConstructor
public class CompensacionAplicacion {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Integer id;
 @Column(name="aplicacion_id",nullable=false,updatable=false) private Integer aplicacionId;
 @Column(name="operacion_id",nullable=false,updatable=false) private Integer operacionId;
 @Column(nullable=false,precision=19,scale=2,updatable=false) private BigDecimal monto;
 @Column(name="fecha_efectiva",nullable=false,updatable=false) private LocalDate fechaEfectiva;
}
