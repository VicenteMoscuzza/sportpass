import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import { AuthService } from './auth.service';

export interface Perfil {
  nombre: string;
  email: string;
  rol: 'USER' | 'STAFF' | 'ADMIN';
  createdAt: string | null;
  comprasAprobadas: number;
  entradasProximas: number;
}

@Injectable({ providedIn: 'root' })
export class PerfilService {
  private http = inject(HttpClient);
  private authService = inject(AuthService);
  private apiUrl = '/api/perfil';

  obtener(): Observable<Perfil> {
    return this.http.get<Perfil>(this.apiUrl);
  }

  /** Cambia el nombre y lo actualiza en la sesión (así el header lo muestra al instante). */
  actualizarNombre(nombre: string): Observable<Perfil> {
    return this.http.put<Perfil>(this.apiUrl, { nombre })
      .pipe(tap(perfil => this.authService.actualizarNombre(perfil.nombre)));
  }

  cambiarPassword(actual: string, nueva: string): Observable<void> {
    return this.http.put<void>(`${this.apiUrl}/password`, { actual, nueva });
  }
}
