package com.lionsun.cobranzas.entity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.*;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.Nationalized;
@Entity @Table(name="pago",schema="dbo") @Immutable @Getter @Setter @NoArgsConstructor
public class Pago {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Integer id;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="cobranza_id",nullable=false,updatable=false) private Cobranza cobranza;
 @Column(nullable=false,updatable=false) private Integer posicion;
 @Column(name="codigo_unico",nullable=false,length=100,updatable=false) private String codigoUnico;
 @Column(nullable=false,precision=19,scale=2,updatable=false) private BigDecimal monto;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=24,updatable=false) private MetodoPago metodo;
 @Column(name="fecha_pago",nullable=false,updatable=false) private LocalDate fechaPago;
 @Nationalized @Column(name="referencia_externa",length=100,updatable=false) private String referencia;
}