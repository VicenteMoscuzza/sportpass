import { Component, OnInit, inject, signal } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';

const PASSWORD_MIN = 6;

function passwordsIguales(group: AbstractControl): ValidationErrors | null {
  const nueva = group.get('nueva')?.value;
  const confirmar = group.get('confirmar')?.value;
  return nueva && confirmar && nueva !== confirmar ? { distintas: true } : null;
}

/** Pantalla del link del mail: valida el link y deja elegir la nueva contraseña. */
@Component({
  selector: 'app-restablecer',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './restablecer.component.html',
  styleUrls: ['../login/login.component.scss', '../auth-extra.scss']
})
export class RestablecerComponent implements OnInit {
  private fb = inject(FormBuilder);
  private authService = inject(AuthService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);

  readonly passwordMin = PASSWORD_MIN;
  /** validando → formulario | invalido */
  readonly estado = signal<'validando' | 'formulario' | 'invalido'>('validando');
  readonly loading = signal(false);
  readonly error = signal('');
  readonly mostrar = signal(false);
  private token = '';

  readonly form = this.fb.nonNullable.group({
    nueva: ['', [Validators.required, Validators.minLength(PASSWORD_MIN)]],
    confirmar: ['', Validators.required]
  }, { validators: passwordsIguales });

  ngOnInit(): void {
    this.token = this.route.snapshot.queryParamMap.get('token') ?? '';
    if (!this.token) {
      this.estado.set('invalido');
      return;
    }
    this.authService.validarLinkRecuperacion(this.token).subscribe({
      next: () => this.estado.set('formulario'),
      error: () => this.estado.set('invalido')
    });
  }

  onSubmit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.loading.set(true);
    this.error.set('');

    this.authService.restablecerPassword(this.token, this.form.getRawValue().nueva).subscribe({
      next: () => this.router.navigate(['/auth/login'], { queryParams: { restablecida: 1 } }),
      error: (err: HttpErrorResponse) => {
        this.loading.set(false);
        if (err.status === 400 && typeof err.error?.message === 'string' && err.error.message.includes('link')) {
          this.estado.set('invalido');
          return;
        }
        this.error.set(err.error?.message ?? 'No se pudo cambiar la contraseña. Probá de nuevo.');
      }
    });
  }

  invalido(campo: 'nueva' | 'confirmar'): boolean {
    const c = this.form.controls[campo];
    return c.touched && c.invalid;
  }
}
