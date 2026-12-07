import { Component, OnInit, inject, signal } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { Perfil, PerfilService } from '../../../core/services/perfil.service';
import { NavbarComponent } from '../../../shared/navbar/navbar.component';

const PASSWORD_MIN = 6;

function passwordsIguales(group: AbstractControl): ValidationErrors | null {
  const nueva = group.get('nueva')?.value;
  const confirmar = group.get('confirmar')?.value;
  return nueva && confirmar && nueva !== confirmar ? { distintas: true } : null;
}

/** El mensaje que manda el backend ({ message }) o uno genérico. */
function mensajeDeError(err: unknown, porDefecto: string): string {
  const mensaje = (err as HttpErrorResponse)?.error?.message;
  return typeof mensaje === 'string' && mensaje ? mensaje : porDefecto;
}

@Component({
  selector: 'app-perfil',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, NavbarComponent],
  templateUrl: './perfil.component.html',
  styleUrls: ['./perfil.component.scss']
})
export class PerfilComponent implements OnInit {
  private fb = inject(FormBuilder);
  private perfilService = inject(PerfilService);

  readonly passwordMin = PASSWORD_MIN;
  readonly perfil = signal<Perfil | null>(null);
  readonly loading = signal(true);
  readonly errorCarga = signal(false);

  readonly guardandoDatos = signal(false);
  readonly mensajeDatos = signal<{ ok: boolean; texto: string } | null>(null);

  readonly guardandoPassword = signal(false);
  readonly mensajePassword = signal<{ ok: boolean; texto: string } | null>(null);
  readonly mostrarPasswords = signal(false);

  readonly datosForm = this.fb.nonNullable.group({
    nombre: ['', [Validators.required, Validators.maxLength(100)]]
  });

  readonly passwordForm = this.fb.nonNullable.group({
    actual: ['', Validators.required],
    nueva: ['', [Validators.required, Validators.minLength(PASSWORD_MIN)]],
    confirmar: ['', Validators.required]
  }, { validators: passwordsIguales });

  ngOnInit(): void {
    this.perfilService.obtener().subscribe({
      next: (perfil) => {
        this.perfil.set(perfil);
        this.datosForm.setValue({ nombre: perfil.nombre });
        this.loading.set(false);
      },
      error: () => {
        this.errorCarga.set(true);
        this.loading.set(false);
      }
    });
  }

  guardarDatos(): void {
    this.mensajeDatos.set(null);
    const nombre = this.datosForm.getRawValue().nombre.trim();
    if (this.datosForm.invalid || !nombre) {
      this.datosForm.markAllAsTouched();
      return;
    }
    if (nombre === this.perfil()?.nombre) {
      this.mensajeDatos.set({ ok: true, texto: 'No hay cambios para guardar.' });
      return;
    }

    this.guardandoDatos.set(true);
    this.perfilService.actualizarNombre(nombre).subscribe({
      next: (perfil) => {
        this.perfil.set(perfil);
        this.datosForm.setValue({ nombre: perfil.nombre });
        this.datosForm.markAsPristine();
        this.guardandoDatos.set(false);
        this.mensajeDatos.set({ ok: true, texto: 'Guardamos tu nombre.' });
      },
      error: (err) => {
        this.guardandoDatos.set(false);
        this.mensajeDatos.set({ ok: false, texto: mensajeDeError(err, 'No se pudo guardar el nombre.') });
      }
    });
  }

  cambiarPassword(): void {
    this.mensajePassword.set(null);
    if (this.passwordForm.invalid) {
      this.passwordForm.markAllAsTouched();
      return;
    }
    const { actual, nueva } = this.passwordForm.getRawValue();

    this.guardandoPassword.set(true);
    this.perfilService.cambiarPassword(actual, nueva).subscribe({
      next: () => {
        this.guardandoPassword.set(false);
        this.passwordForm.reset();
        this.mensajePassword.set({ ok: true, texto: 'Cambiaste tu contraseña.' });
      },
      error: (err) => {
        this.guardandoPassword.set(false);
        this.mensajePassword.set({ ok: false, texto: mensajeDeError(err, 'No se pudo cambiar la contraseña.') });
      }
    });
  }

  invalido(form: 'datos' | 'password', campo: string): boolean {
    const grupo: AbstractControl = form === 'datos' ? this.datosForm : this.passwordForm;
    const control = grupo.get(campo);
    return !!control && control.touched && control.invalid;
  }

  iniciales(nombre: string): string {
    const partes = nombre.trim().split(/\s+/).filter(Boolean);
    if (partes.length === 0) return '?';
    return (partes.length === 1 ? partes[0].slice(0, 2) : partes[0][0] + partes[partes.length - 1][0]).toUpperCase();
  }

  formatFecha(fecha: string | null): string {
    if (!fecha) return '—';
    return new Date(fecha).toLocaleDateString('es-AR', { day: 'numeric', month: 'long', year: 'numeric' });
  }
}
