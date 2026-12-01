import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { signal } from '@angular/core';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { Layout } from './layout';
import { AutenticacionService, Usuario } from '../auth/autenticacion.service';
import { of } from 'rxjs';

describe('Layout y panel móvil', () => {
  beforeEach(() => {
    Object.defineProperty(HTMLDialogElement.prototype, 'showModal', { configurable: true, value: function(this: HTMLDialogElement) { this.setAttribute('open', ''); } });
    Object.defineProperty(HTMLDialogElement.prototype, 'close', { configurable: true, value: function(this: HTMLDialogElement) { this.removeAttribute('open'); this.dispatchEvent(new Event('close')); } });
    const usuario = signal<Usuario | null>({ id: 1, nombre: 'Persona de prueba', username: 'prueba', rol: 'ADMINISTRADOR', activo: true });
    TestBed.configureTestingModule({ imports: [Layout], providers: [provideRouter([]), { provide: AutenticacionService, useValue: { usuario, cerrarSesion: vi.fn(() => of(undefined)) } }] });
  });
  it('delega el título de Inicio al dashboard y conserva identidad, navegación y logout', () => {
    const fixture = TestBed.createComponent(Layout); fixture.detectChanges();
    const host = fixture.nativeElement as HTMLElement;
    expect(host.querySelector('.cabecera')).toBeNull();
    expect(host.querySelector('.rotulo-nav')).toBeNull();
    expect(host.querySelector('nav a[href="/app"]')?.textContent).toContain('Inicio');
    expect(host.querySelector('.lateral .cuenta')?.textContent).toContain('Persona de prueba');
    expect(host.querySelector('.lateral .salir')?.textContent).toContain('Cerrar sesión');
    expect(host.querySelector('dialog nav')).toBeNull();
  });
  it('abre como dialog, ofrece cierre explícito y devuelve foco al botón Menú', () => {
    const fixture = TestBed.createComponent(Layout); fixture.detectChanges();
    const host = fixture.nativeElement as HTMLElement;
    const boton = host.querySelector<HTMLButtonElement>('.menu')!;
    boton.click(); fixture.detectChanges();
    const panel = host.querySelector<HTMLDialogElement>('dialog')!;
    expect(panel.open).toBe(true);
    expect(boton.getAttribute('aria-expanded')).toBe('true');
    expect(panel.querySelector('.cuenta')?.textContent).toContain('ADMINISTRADOR');
    expect(panel.querySelector('.salir')).not.toBeNull();
    panel.querySelector<HTMLButtonElement>('.cerrar')!.click(); fixture.detectChanges();
    expect(panel.open).toBe(false);
    expect(boton.getAttribute('aria-expanded')).toBe('false');
    expect(document.activeElement).toBe(boton);
  });
  it('sincroniza el estado al recibir cierre nativo (por ejemplo Escape)', () => {
    const fixture = TestBed.createComponent(Layout); fixture.detectChanges();
    fixture.componentInstance.abrirMenu(); fixture.detectChanges();
    fixture.nativeElement.querySelector('dialog').close(); fixture.detectChanges();
    expect(fixture.componentInstance.menuAbierto()).toBe(false);
    expect(fixture.nativeElement.querySelector('dialog nav')).toBeNull();
  });
  it('ignora un cierre atrasado si el panel ya se abrió nuevamente', () => {
    const fixture = TestBed.createComponent(Layout); fixture.detectChanges();
    const host = fixture.nativeElement as HTMLElement;
    const boton = host.querySelector<HTMLButtonElement>('.menu')!;
    const panel = host.querySelector<HTMLDialogElement>('dialog')!;
    boton.click(); panel.close(); boton.click(); panel.dispatchEvent(new Event('close')); fixture.detectChanges();
    expect(panel.open).toBe(true); expect(fixture.componentInstance.menuAbierto()).toBe(true);
    expect(host.querySelector('dialog nav a')).not.toBeNull(); expect(boton.getAttribute('aria-expanded')).toBe('true');
  });
});
