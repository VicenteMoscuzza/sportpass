import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';

/** "Olvidé mi contraseña": pide el email y manda el link para restablecerla. */
@Component({
  selector: 'app-recuperar',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './recuperar.component.html',
  styleUrls: ['../login/login.component.scss', '../auth-extra.scss']
})
export class RecuperarComponent {
  private fb = inject(FormBuilder);
  private authService = inject(AuthService);

  readonly loading = signal(false);
  readonly enviado = signal(false);
  readonly error = signal('');

  readonly form = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email]]
  });

  onSubmit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.loading.set(true);
    this.error.set('');

    this.authService.solicitarRecuperacion(this.form.getRawValue().email.trim()).subscribe({
      next: () => {
        this.loading.set(false);
        this.enviado.set(true);
      },
      error: () => {
        this.loading.set(false);
        this.error.set('No pudimos procesar el pedido. Probá de nuevo en un rato.');
      }
    });
  }

  volverAIntentar(): void {
    this.enviado.set(false);
  }
}
