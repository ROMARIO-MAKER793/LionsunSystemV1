package com.lionsun.entity;

import java.time.LocalDateTime;

import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import lombok.Getter;
import lombok.Setter;


@MappedSuperclass
@Getter
@Setter
public abstract class BaseEntity {
	
	private LocalDateTime fechaCreacion;
	
	private LocalDateTime fechaActualizacion;

	
	@PrePersist
	protected void onCreate() {
		
		this.fechaCreacion = LocalDateTime.now();
	}
	
	@PreUpdate
	protected void onUpdate() {

		this.fechaActualizacion = LocalDateTime.now();
	}
	
		
}
