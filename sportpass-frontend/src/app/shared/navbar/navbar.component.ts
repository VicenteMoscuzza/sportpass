import { Component, OnInit, inject } from '@angular/core';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { CompraService } from '../../core/services/compra.service';

/**
 * Barra superior común a todas las vistas logueadas.
 * Las acciones propias de cada página (Volver, Cancelar, Guardar...) se pasan como contenido:
 *   <app-navbar><button class="btn-back" (click)="volver()">← Volver</button></app-navbar>
 */
@Component({
  selector: 'app-navbar',
  standalone: true,
  imports: [RouterLink, RouterLinkActive],
  templateUrl: './navbar.component.html',
  styleUrls: ['./navbar.component.scss']
})
export class NavbarComponent implements OnInit {
  private authService = inject(AuthService);
  private compraService = inject(CompraService);
  private router = inject(Router);

  readonly entradasProximas = this.compraService.entradasProximas;
  nombre = '';
  esAdmin = false;

  ngOnInit(): void {
    this.nombre = this.authService.getNombre();
    this.esAdmin = this.authService.isAdmin();
    // Se refresca en cada vista: así el badge queda al día después de una compra o de un evento jugado.
    if (this.authService.isAuthenticated()) {
      this.compraService.refrescarEntradasProximas();
    }
  }

  logout(): void {
    this.authService.logout().subscribe({
      next: () => {
        this.compraService.limpiarEntradasProximas();
        this.router.navigate(['/auth/login']);
      }
    });
  }
}
