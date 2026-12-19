import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface EventoControl {
  id: number;
  nombre: string;
  fecha: string;
  estado: string;
  estadioNombre: string;
  vendidas: number;
  ingresadas: number;
}

export interface Contador {
  ingresadas: number;
  vendidas: number;
}

export type ResultadoControl =
  | 'VALIDA' | 'YA_INGRESADA' | 'OTRO_EVENTO' | 'NO_PAGADA' | 'EVENTO_CANCELADO' | 'INEXISTENTE';

export interface Validacion {
  resultado: ResultadoControl;
  titulo: string;
  detalle: string | null;
  codigo: string;
  zona: string | null;
  lugar: string | null;
  titular: string | null;
  ingresadaEn: string | null;
  ingresadaPor: string | null;
  contador: Contador;
}

/** Control de ingreso en la puerta (rol STAFF o ADMIN). */
@Injectable({ providedIn: 'root' })
export class ControlService {
  private http = inject(HttpClient);
  private apiUrl = '/api/control';

  /** Eventos de hoy en adelante (y los que empezaron hace pocas horas), con ingresados / vendidos. */
  getEventos(): Observable<EventoControl[]> {
    return this.http.get<EventoControl[]>(`${this.apiUrl}/eventos`);
  }

  getContador(eventoId: number): Observable<Contador> {
    return this.http.get<Contador>(`${this.apiUrl}/eventos/${eventoId}/contador`);
  }

  /** Siempre responde 200 con el resultado; si es VALIDA, el ingreso ya quedó registrado. */
  validar(codigo: string, eventoId: number): Observable<Validacion> {
    return this.http.post<Validacion>(`${this.apiUrl}/validar`, { codigo, eventoId });
  }
}
