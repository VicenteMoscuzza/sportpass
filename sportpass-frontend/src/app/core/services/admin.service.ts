import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { EstadoCompra } from './compra.service';

export interface UsuarioAdmin {
  id: number;
  email: string;
  nombre: string;
  rol: 'USER' | 'ADMIN';
  createdAt: string | null;
  comprasAprobadas: number;
}

export interface EntradaAdmin {
  id: number;
  eventoNombre: string;
  zonaNombre: string;
  fila: string;
  numero: number;
  codigoQr: string;
}

export interface CompraAdmin {
  id: number;
  usuarioEmail: string;
  usuarioNombre: string;
  fecha: string;
  estado: EstadoCompra;
  total: number;
  entradas: EntradaAdmin[];
}

/** Lecturas del panel de administración (usuarios y compras). Los eventos están en EventosService. */
@Injectable({ providedIn: 'root' })
export class AdminService {
  private http = inject(HttpClient);
  private apiUrl = '/api/admin';

  getUsuarios(): Observable<UsuarioAdmin[]> {
    return this.http.get<UsuarioAdmin[]>(`${this.apiUrl}/usuarios`);
  }

  getCompras(): Observable<CompraAdmin[]> {
    return this.http.get<CompraAdmin[]>(`${this.apiUrl}/compras`);
  }
}
