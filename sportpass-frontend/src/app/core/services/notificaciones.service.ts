import { Injectable, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';

export type TipoNotificacion =
  | 'COMPRA_APROBADA' | 'PAGO_RECHAZADO' | 'RESERVA_VENCIDA'
  | 'EVENTO_CANCELADO' | 'EVENTO_POSTERGADO' | 'EVENTO_REACTIVADO' | 'EVENTO_REPROGRAMADO';

export interface Notificacion {
  id: number;
  tipo: TipoNotificacion | null;
  mensaje: string;
  link: string | null;
  leida: boolean;
  fecha: string;
}

/** Estado compartido de las notificaciones (la campanita del header). */
@Injectable({ providedIn: 'root' })
export class NotificacionesService {
  private http = inject(HttpClient);
  private apiUrl = '/api/notificaciones';

  readonly items = signal<Notificacion[]>([]);
  readonly noLeidas = signal(0);
  readonly hayNoLeidas = computed(() => this.noLeidas() > 0);

  refrescar(): void {
    this.http.get<{ items: Notificacion[]; noLeidas: number }>(this.apiUrl).subscribe({
      next: (r) => {
        this.items.set(r.items);
        this.noLeidas.set(r.noLeidas);
      },
      error: () => {}
    });
  }

  marcarLeida(n: Notificacion): void {
    if (n.leida) return;
    // Optimista: se marca al instante y se avisa al backend.
    this.items.update(lista => lista.map(x => (x.id === n.id ? { ...x, leida: true } : x)));
    this.noLeidas.update(c => Math.max(c - 1, 0));
    this.http.put<void>(`${this.apiUrl}/${n.id}/leida`, {}).subscribe({ error: () => this.refrescar() });
  }

  marcarTodasLeidas(): void {
    this.items.update(lista => lista.map(x => ({ ...x, leida: true })));
    this.noLeidas.set(0);
    this.http.put<void>(`${this.apiUrl}/leidas`, {}).subscribe({ error: () => this.refrescar() });
  }

  limpiar(): void {
    this.items.set([]);
    this.noLeidas.set(0);
  }
}
