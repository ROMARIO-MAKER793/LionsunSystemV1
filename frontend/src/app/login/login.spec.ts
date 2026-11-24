import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { Subject, throwError } from 'rxjs';
import { Login } from './login';
import { AutenticacionService } from '../auth/autenticacion.service';
import { beforeEach, describe, expect, it, vi } from 'vitest';

describe('Formulario de acceso', () => {
  const ingresar = vi.fn();
  beforeEach(() => {
    ingresar.mockReset();
    TestBed.configureTestingModule({ imports: [Login], providers: [provideRouter([]), { provide: AutenticacionService, useValue: { ingresar } }] });
  });
  it('valida obligatorios sin llamar a la API y permite mostrar contraseña', () => {
    const fixture = TestBed.createComponent(Login);
    fixture.detectChanges();
    fixture.componentInstance.ingresar(); fixture.detectChanges();
    expect(ingresar).not.toHaveBeenCalled();
    expect(fixture.nativeElement.textContent).toContain('Ingresa tu contraseña');
    fixture.nativeElement.querySelector('.mostrar').click(); fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('#password').type).toBe('text');
  });
  it.each([401, 403, 0, 500])('muestra un error seguro para %s y limpia el campo contraseña', status => {
    ingresar.mockReturnValue(throwError(() => new HttpErrorResponse({ status })));
    const fixture = TestBed.createComponent(Login);
    fixture.componentInstance.form.setValue({ usuario: 'prueba', password: 'secreto-de-prueba' });
    fixture.componentInstance.ingresar(); fixture.detectChanges();
    const mensaje = fixture.nativeElement.querySelector('[role=alert]').textContent;
    expect(mensaje).not.toContain('secreto-de-prueba');
    if (status === 401) expect(mensaje).toContain('Usuario o contraseña incorrectos');
    if (status === 0) expect(mensaje).toContain('No se pudo conectar');
    expect(fixture.componentInstance.form.controls.password.value).toBe('');
    expect(fixture.componentInstance.cargando()).toBe(false);
  });
  it('deshabilita el envío y evita solicitudes duplicadas durante la carga', () => {
    const pendiente = new Subject(); ingresar.mockReturnValue(pendiente);
    const fixture = TestBed.createComponent(Login);
    fixture.componentInstance.form.setValue({ usuario: 'prueba', password: 'clave' });
    fixture.componentInstance.ingresar(); fixture.detectChanges();
    fixture.componentInstance.ingresar();
    expect(ingresar).toHaveBeenCalledTimes(1);
    expect(fixture.nativeElement.querySelector('[type=submit]').disabled).toBe(true);
    pendiente.complete();
  });
});
