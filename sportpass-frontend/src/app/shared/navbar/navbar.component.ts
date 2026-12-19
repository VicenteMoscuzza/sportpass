import { Component, ElementRef, HostListener, OnInit, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { CompraService } from '../../core/services/compra.service';
import { NotificacionesService } from '../../core/services/notificaciones.service';
import { BuscadorComponent } from '../buscador/buscador.component';
import { NotificacionesComponent } from '../notificaciones/notificaciones.component';

/**
 * Barra superior común a todas las vistas logueadas.
 * Las acciones propias de cada página (Volver, Cancelar, Guardar...) se pasan como contenido:
 *   <app-navbar><button class="btn-back" (click)="volver()">← Volver</button></app-navbar>
 * Mi perfil, Panel Admin y Cerrar sesión están en el menú que se abre al tocar el nombre del usuario.
 */
@Component({
  selector: 'app-navbar',
  standalone: true,
  imports: [RouterLink, RouterLinkActive, BuscadorComponent, NotificacionesComponent],
  templateUrl: './navbar.component.html',
  styleUrls: ['./navbar.component.scss']
})
export class NavbarComponent implements OnInit {
  private authService = inject(AuthService);
  private compraService = inject(CompraService);
  private notificacionesService = inject(NotificacionesService);
  private router = inject(Router);
  private host: ElementRef<HTMLElement> = inject(ElementRef);

  readonly entradasProximas = this.compraService.entradasProximas;
  readonly menuAbierto = signal(false);

  /** Reactivo: si el usuario cambia su nombre en Mi perfil, el header se actualiza solo. */
  private readonly user = toSignal(this.authService.isLoggedIn(), { initialValue: this.authService.getUser() });
  readonly nombre = computed(() => this.user()?.nombre ?? '');
  readonly email = computed(() => this.user()?.email ?? '');
  readonly esAdmin = computed(() => this.user()?.rol === 'ADMIN');
  readonly esStaff = computed(() => this.user()?.rol === 'STAFF');
  readonly puedeControlar = computed(() => this.esAdmin() || this.esStaff());
  readonly iniciales = computed(() => this.calcularIniciales(this.nombre() || this.email()));

  ngOnInit(): void {
    // Se refresca en cada vista: así el badge queda al día después de una compra o de un evento jugado.
    if (this.authService.isAuthenticated()) {
      this.compraService.refrescarEntradasProximas();
      // Una vez por carga de la app: toma cambios de rol (p. ej. un admin te hizo Staff).
      this.authService.refrescarUsuario();
    }
  }

  toggleMenu(): void {
    this.menuAbierto.update(abierto => !abierto);
  }

  cerrarMenu(): void {
    this.menuAbierto.set(false);
  }

  /** Clic fuera del menú: se cierra. */
  @HostListener('document:click', ['$event'])
  onDocumentClick(event: MouseEvent): void {
    if (!this.menuAbierto()) return;
    const menu = this.host.nativeElement.querySelector('.user-menu');
    if (menu && !menu.contains(event.target as Node)) this.cerrarMenu();
  }

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (!this.menuAbierto()) return;
    this.cerrarMenu();
    this.host.nativeElement.querySelector<HTMLButtonElement>('.user-trigger')?.focus();
  }

  logout(): void {
    this.cerrarMenu();
    this.authService.logout().subscribe({
      next: () => {
        this.compraService.limpiarEntradasProximas();
        this.notificacionesService.limpiar();
        this.router.navigate(['/auth/login']);
      }
    });
  }

  private calcularIniciales(texto: string): string {
    const partes = texto.trim().split(/\s+/).filter(Boolean);
    if (partes.length === 0) return '?';
    const letras = partes.length === 1 ? partes[0].slice(0, 2) : partes[0][0] + partes[partes.length - 1][0];
    return letras.toUpperCase();
  }
}
