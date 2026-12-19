import { Injectable, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface CompraRequest {
  eventoZonaId: number;
  asientoId: number | null;
  cantidad: number;
}

export interface EntradaInfo {
  id: number;
  zonaNombre: string;
  fila: string;
  numero: number;
  codigoQr: string;
  /** Cuándo se escaneó en la puerta; null si todavía no se usó. */
  ingresadaEn: string | null;
}

export type EstadoCompra = 'PENDIENTE' | 'APROBADA' | 'RECHAZADA' | 'EXPIRADA';

export interface CompraResponse {
  id: number;
  estado: EstadoCompra;
  total: number;
  entradas: EntradaInfo[];
}

/** Una compra del usuario para "Mis entradas". `entradas` solo viene con datos si está APROBADA. */
export interface MiCompra {
  id: number;
  estado: EstadoCompra;
  fecha: string;
  total: number;
  /** Solo en PENDIENTE: cuándo se libera el lugar si no se paga. */
  reservaVence: string | null;
  /** Solo en PENDIENTE con el link de Mercado Pago vigente: para retomar el pago. */
  checkoutUrl: string | null;
  /** Hasta cuándo sirve checkoutUrl. */
  pagoVence: string | null;
  cantidad: number;
  eventoId: number;
  eventoNombre: string;
  eventoFecha: string;
  eventoEstado: 'ACTIVO' | 'CANCELADO' | 'POSTERGADO' | 'FINALIZADO' | null;
  estadioNombre: string;
  estadioDireccion: string;
  estadioCiudad: string;
  zonaNombre: string;
  /** Solo en APROBADA. */
  googleCalendarUrl: string | null;
  comoLlegarUrl: string | null;
  entradas: EntradaInfo[];
}

@Injectable({ providedIn: 'root' })
export class CompraService {
  private apiUrl = '/api/compras';

  /** Entradas pagadas para eventos futuros. Lo muestra el badge del navbar. */
  readonly entradasProximas = signal(0);

  constructor(private http: HttpClient) {}

  iniciarPago(request: CompraRequest): Observable<{ checkoutUrl: string, preferenceId: string }> {
    return this.http.post<{ checkoutUrl: string, preferenceId: string }>(
      `${this.apiUrl}/iniciar-pago`, request
    );
  }

  /** Estado de una compra propia. Con paymentId el backend verifica ese pago con Mercado Pago. */
  verificarCompra(compraId: number, paymentId: string | null): Observable<CompraResponse> {
    const params: Record<string, string> = paymentId ? { paymentId } : {};
    return this.http.get<CompraResponse>(`${this.apiUrl}/${compraId}`, { params });
  }

  /** Archivo .ics del evento de una compra pagada (lo sirve el backend con la sesión). */
  calendarioIcsUrl(compraId: number): string {
    return `${this.apiUrl}/${compraId}/calendario.ics`;
  }

  misCompras(): Observable<MiCompra[]> {
    return this.http.get<MiCompra[]>(`${this.apiUrl}/mias`);
  }

  /** Vuelve a pedir el contador del badge. Si falla, deja el valor anterior. */
  refrescarEntradasProximas(): void {
    this.http.get<{ cantidad: number }>(`${this.apiUrl}/mias/proximas/count`)
      .subscribe({ next: (r) => this.entradasProximas.set(r.cantidad), error: () => {} });
  }

  limpiarEntradasProximas(): void {
    this.entradasProximas.set(0);
  }
}
