import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { CompraService, MiCompra } from '../../../core/services/compra.service';
import { NavbarComponent } from '../../../shared/navbar/navbar.component';
import { QrCodeComponent } from '../../../shared/qr-code/qr-code.component';

/**
 * Entradas del usuario agrupadas por lo que puede hacer con ellas:
 *  - Pendientes de pago: PENDIENTE (reserva tomada, todavía no se pagó).
 *  - Próximas:           APROBADA de eventos que todavía no se jugaron (tienen código de acceso).
 *  - Pasadas:            APROBADA de eventos ya jugados.
 *  - Historial:          RECHAZADA / EXPIRADA (el lugar se liberó, no hay entrada).
 */
@Component({
  selector: 'app-mis-entradas',
  standalone: true,
  imports: [RouterLink, NavbarComponent, QrCodeComponent],
  templateUrl: './mis-entradas.component.html',
  styleUrls: ['./mis-entradas.component.scss']
})
export class MisEntradasComponent implements OnInit {
  private compraService = inject(CompraService);
  private router = inject(Router);

  readonly loading = signal(true);
  readonly error = signal(false);
  private readonly compras = signal<MiCompra[]>([]);
  private readonly ahora = Date.now();

  readonly pendientes = computed(() => this.compras().filter(c => c.estado === 'PENDIENTE'));

  readonly proximas = computed(() => this.compras()
    .filter(c => c.estado === 'APROBADA' && this.esFutura(c))
    .sort((a, b) => this.time(a.eventoFecha) - this.time(b.eventoFecha)));

  readonly pasadas = computed(() => this.compras()
    .filter(c => c.estado === 'APROBADA' && !this.esFutura(c))
    .sort((a, b) => this.time(b.eventoFecha) - this.time(a.eventoFecha)));

  readonly historial = computed(() => this.compras()
    .filter(c => c.estado === 'RECHAZADA' || c.estado === 'EXPIRADA'));

  readonly vacio = computed(() => this.compras().length === 0);

  ngOnInit(): void {
    this.compraService.misCompras().subscribe({
      next: (compras) => {
        this.compras.set(compras);
        this.loading.set(false);
      },
      error: () => {
        this.error.set(true);
        this.loading.set(false);
      }
    });
  }

  /** Vuelve a la pantalla de pago de Mercado Pago de esta misma reserva. */
  continuarPago(compra: MiCompra): void {
    if (compra.checkoutUrl) window.location.href = compra.checkoutUrl;
  }

  /** Vuelve a consultar el pago con Mercado Pago, en la misma pantalla de resultado del checkout. */
  calendarioIcsUrl(compra: MiCompra): string {
    return this.compraService.calendarioIcsUrl(compra.id);
  }

  verificarPago(compra: MiCompra): void {
    this.router.navigate(['/checkout/resultado'], { queryParams: { external_reference: compra.id } });
  }

  reservaVencida(compra: MiCompra): boolean {
    return !!compra.reservaVence && this.time(compra.reservaVence) <= this.ahora;
  }

  esGeneral(fila: string): boolean {
    return fila === 'GENERAL';
  }

  formatFecha(fecha: string): string {
    return new Date(fecha).toLocaleDateString('es-AR', {
      weekday: 'long', day: 'numeric', month: 'long', year: 'numeric'
    });
  }

  formatFechaCorta(fecha: string): string {
    return new Date(fecha).toLocaleDateString('es-AR', { day: 'numeric', month: 'short', year: 'numeric' });
  }

  formatHora(fecha: string): string {
    return new Date(fecha).toLocaleTimeString('es-AR', { hour: '2-digit', minute: '2-digit' });
  }

  formatPrecio(precio: number): string {
    return new Intl.NumberFormat('es-AR', {
      style: 'currency', currency: 'ARS', maximumFractionDigits: 0
    }).format(precio);
  }

  private esFutura(c: MiCompra): boolean {
    return !!c.eventoFecha && this.time(c.eventoFecha) > this.ahora;
  }

  private time(fecha: string): number {
    return new Date(fecha).getTime();
  }
}
