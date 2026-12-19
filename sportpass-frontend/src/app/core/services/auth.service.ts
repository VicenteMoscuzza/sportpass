import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, BehaviorSubject } from 'rxjs';
import { tap } from 'rxjs/operators';

export interface UserInfo {
  email: string;
  nombre: string;
  rol: string;
}

@Injectable({
  providedIn: 'root'
})
export class AuthService {

  private apiUrl = '/api/auth';
  private currentUser = new BehaviorSubject<UserInfo | null>(this.loadUser());

  constructor(private http: HttpClient) {}

  login(email: string, password: string): Observable<UserInfo> {
    return this.http.post<UserInfo>(`${this.apiUrl}/login`, { email, password }, { withCredentials: true })
      .pipe(tap(user => this.saveUser(user)));
  }

  register(email: string, password: string, nombre: string): Observable<UserInfo> {
    return this.http.post<UserInfo>(`${this.apiUrl}/register`, { email, password, nombre }, { withCredentials: true })
      .pipe(tap(user => this.saveUser(user)));
  }

  logout(): Observable<void> {
    return this.http.post<void>(`${this.apiUrl}/logout`, {}, { withCredentials: true })
      .pipe(tap(() => this.clearUser()));
  }

  /** "Olvidé mi contraseña": el backend responde igual exista o no la cuenta. */
  solicitarRecuperacion(email: string): Observable<void> {
    return this.http.post<void>(`${this.apiUrl}/recuperar`, { email });
  }

  /** Error 400 si el link no existe, ya se usó o venció. */
  validarLinkRecuperacion(token: string): Observable<void> {
    return this.http.get<void>(`${this.apiUrl}/restablecer/validar`, { params: { token } });
  }

  restablecerPassword(token: string, nueva: string): Observable<void> {
    return this.http.post<void>(`${this.apiUrl}/restablecer`, { token, nueva });
  }

  private saveUser(user: UserInfo): void {
    sessionStorage.setItem('user', JSON.stringify(user));
    this.currentUser.next(user);
  }

  private clearUser(): void {
    sessionStorage.removeItem('user');
    this.currentUser.next(null);
  }

  private loadUser(): UserInfo | null {
    const user = sessionStorage.getItem('user');
    return user ? JSON.parse(user) : null;
  }

  /** Después de editar el perfil: mismo usuario, nombre nuevo. */
  actualizarNombre(nombre: string): void {
    const user = this.currentUser.getValue();
    if (user) this.saveUser({ ...user, nombre });
  }

  getUser(): UserInfo | null {
    return this.currentUser.getValue();
  }

  getNombre(): string {
    return this.currentUser.getValue()?.nombre || '';
  }

  getRol(): string {
    return this.currentUser.getValue()?.rol || '';
  }

  isAuthenticated(): boolean {
    return this.currentUser.getValue() !== null;
  }

  isLoggedIn(): Observable<UserInfo | null> {
    return this.currentUser.asObservable();
  }
  isAdmin(): boolean {
    return this.currentUser.getValue()?.rol === 'ADMIN';
  }

  /** Staff y admins pueden usar el control de ingreso (/control). */
  puedeControlar(): boolean {
    const rol = this.currentUser.getValue()?.rol;
    return rol === 'STAFF' || rol === 'ADMIN';
  }

  private refrescado = false;

  /**
   * Trae nombre y rol actuales desde el backend, una vez por carga de la app.
   * Así, si un admin te da o te saca el rol Staff, el menú se actualiza sin volver a iniciar sesión.
   */
  refrescarUsuario(): void {
    if (this.refrescado || !this.isAuthenticated()) return;
    this.refrescado = true;
    this.http.get<UserInfo>(`${this.apiUrl}/me`, { withCredentials: true }).subscribe({
      next: user => this.saveUser(user),
      error: () => (this.refrescado = false)
    });
  }
}