package com.lionsun.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;

import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name="Cliente")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Cliente extends BaseEntity {
	

	@Column(length = 20)
	private String documento;
	
	@Column(nullable = false ,length = 100)
	private String nombre;
	
	@Column(length = 20)
	private String telefono;
	
	@Column(length = 150)
	private String direccion;
	
	@Column(nullable = false)
	private Boolean activo;

}
