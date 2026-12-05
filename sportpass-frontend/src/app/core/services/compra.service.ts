import { Injectable } from '@angular/core';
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
}

export interface CompraResponse {
  id: number;
  estado: 'PENDIENTE' | 'APROBADA' | 'RECHAZADA' | 'EXPIRADA';
  total: number;
  entradas: EntradaInfo[];
}

@Injectable({ providedIn: 'root' })
export class CompraService {
  private apiUrl = '/api/compras';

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
}
