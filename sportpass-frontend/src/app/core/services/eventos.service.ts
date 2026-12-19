import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface Evento {
  id: number;
  nombre: string;
  descripcion: string;
  fecha: string;
  estado: string;
  estadioNombre: string;
  estadioCiudad: string;
  precioDesde: number;
  /** Solo en el listado de admin. */
  entradasVendidas?: number;
  /** Solo en el listado de admin: entradas ya escaneadas en la puerta. */
  entradasIngresadas?: number;
}

export type EstadoEvento = 'ACTIVO' | 'CANCELADO' | 'POSTERGADO' | 'FINALIZADO';

/** Dónde está la zona en el estadio (cancha vertical: arcos al norte y al sur). */
export type UbicacionZona = 'NORTE' | 'SUR' | 'CABECERAS' | 'OESTE' | 'ESTE' | 'PALCOS';

export interface ZonaInfo {
  id: number;
  zonaId: number;
  zonaNombre: string;
  precio: number;
  capacidadDisponible: number;
  esGeneral: boolean;
  ubicacion: UbicacionZona | null;
}

export interface EventoDetalle {
  id: number;
  nombre: string;
  descripcion: string;
  fecha: string;
  estado: string;
  estadioNombre: string;
  estadioCiudad: string;
  estadioDireccion: string;
  /** Link a Google Maps con el estadio. */
  comoLlegarUrl: string;
  zonas: ZonaInfo[];
}

export interface AsientoInfo {
  id: number;
  fila: string;
  numero: number;
  ocupado: boolean;
}

export interface Estadio {
  id: number;
  nombre: string;
  ciudad: string;
  direccion: string;
}

export interface Zona {
  id: number;
  nombre: string;
}

export interface EventoCreateRequest {
  nombre: string;
  descripcion: string;
  fecha: string; // ISO string
  estadioId: number;
  zonaPrecios: { zonaId: number; precio: number; capacidadDisponible: number }[];
}

export interface EventoUpdateRequest {
  nombre?: string | null;
  descripcion?: string | null;
  fecha?: string | null; // ISO string
  estado?: EstadoEvento | null;
}

@Injectable({ providedIn: 'root' })
export class EventosService {
  private apiUrl = '/api/eventos';
  private adminUrl = '/api/admin';

  constructor(private http: HttpClient) {}

  getProximosEventos(): Observable<Evento[]> {
    return this.http.get<Evento[]>(this.apiUrl);
  }

  getEventoById(id: number): Observable<EventoDetalle> {
    return this.http.get<EventoDetalle>(`${this.apiUrl}/${id}`);
  }

  getAsientosPorZona(eventoId: number, zonaId: number): Observable<AsientoInfo[]> {
    return this.http.get<AsientoInfo[]>(`${this.apiUrl}/${eventoId}/zonas/${zonaId}/asientos`);
  }

  // Admin
  /** Todos los eventos, incluidos los pasados y cancelados. */
  getEventosAdmin(): Observable<Evento[]> {
    return this.http.get<Evento[]>(`${this.adminUrl}/eventos`);
  }

  getEstadios(): Observable<Estadio[]> {
    return this.http.get<Estadio[]>(`${this.adminUrl}/estadios`);
  }

  getZonasPorEstadio(estadioId: number): Observable<Zona[]> {
    return this.http.get<Zona[]>(`${this.adminUrl}/estadios/${estadioId}/zonas`);
  }

  crearEvento(request: EventoCreateRequest): Observable<EventoDetalle> {
    return this.http.post<EventoDetalle>(`${this.adminUrl}/eventos`, request);
  }

  actualizarEvento(id: number, request: EventoUpdateRequest): Observable<EventoDetalle> {
    return this.http.put<EventoDetalle>(`${this.adminUrl}/eventos/${id}`, request);
  }

  eliminarEvento(id: number): Observable<void> {
    return this.http.delete<void>(`${this.adminUrl}/eventos/${id}`);
  }
}

