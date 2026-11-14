package com.lionsun.cobranzas.entity;
import com.lionsun.guias.entity.Venta;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.*;
import org.hibernate.annotations.Immutable;
@Entity @Table(name="aplicacion_pago",schema="dbo") @Immutable @Getter @Setter @NoArgsConstructor
public class AplicacionPago {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Integer id;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="pago_id",nullable=false,updatable=false) private Pago pago;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="venta_id",nullable=false,updatable=false) private Venta venta;
 @Column(name="operacion_id",nullable=false,updatable=false) private Integer operacionId;
 @Column(nullable=false,updatable=false) private Integer secuencia;
 @Column(name="monto_aplicado",nullable=false,precision=19,scale=2,updatable=false) private BigDecimal montoAplicado;
 @Column(name="fecha_aplicacion",nullable=false,updatable=false) private LocalDate fechaAplicacion;
}