import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AdminService, Rol, UsuarioAdmin } from '../../../core/services/admin.service';
import { AuthService } from '../../../core/services/auth.service';
import { NavbarComponent } from '../../../shared/navbar/navbar.component';

type FiltroRol = 'todos' | Rol;

@Component({
  selector: 'app-admin-usuarios',
  standalone: true,
  imports: [RouterLink, NavbarComponent],
  templateUrl: './admin-usuarios.component.html',
  styleUrls: ['../admin.scss', './admin-usuarios.component.scss']
})
export class AdminUsuariosComponent implements OnInit {
  private adminService = inject(AdminService);
  private authService = inject(AuthService);

  /** Tu propia fila no tiene selector: el backend no deja cambiarse el rol a uno mismo. */
  readonly miEmail = this.authService.getUser()?.email ?? '';
  /** Id del usuario cuyo rol se está guardando (deshabilita su selector). */
  readonly guardandoId = signal<number | null>(null);
  readonly mensaje = signal<{ ok: boolean; texto: string } | null>(null);

  readonly roles: { id: Rol; label: string }[] = [
    { id: 'USER', label: 'Usuario' },
    { id: 'STAFF', label: 'Staff' },
    { id: 'ADMIN', label: 'Admin' }
  ];

  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly filtro = signal<FiltroRol>('todos');
  readonly busqueda = signal('');
  private readonly usuarios = signal<UsuarioAdmin[]>([]);

  readonly filtros: { id: FiltroRol; label: string }[] = [
    { id: 'todos', label: 'Todos' },
    { id: 'USER', label: 'Usuarios' },
    { id: 'STAFF', label: 'Staff' },
    { id: 'ADMIN', label: 'Administradores' }
  ];

  readonly stats = computed(() => {
    const us = this.usuarios();
    return {
      total: us.length,
      admins: us.filter(u => u.rol === 'ADMIN').length,
      staff: us.filter(u => u.rol === 'STAFF').length,
      conCompras: us.filter(u => u.comprasAprobadas > 0).length
    };
  });

  readonly conteo = computed(() => ({
    todos: this.stats().total,
    ADMIN: this.stats().admins,
    STAFF: this.stats().staff,
    USER: this.stats().total - this.stats().admins - this.stats().staff
  }));

  readonly visibles = computed(() => {
    const filtro = this.filtro();
    const q = this.busqueda().trim().toLowerCase();
    return this.usuarios().filter(u =>
      (filtro === 'todos' || u.rol === filtro) &&
      (!q || u.nombre.toLowerCase().includes(q) || u.email.toLowerCase().includes(q)));
  });

  ngOnInit(): void {
    this.adminService.getUsuarios().subscribe({
      next: (usuarios) => {
        this.usuarios.set(usuarios);
        this.loading.set(false);
      },
      error: () => {
        this.error.set('No se pudieron cargar los usuarios.');
        this.loading.set(false);
      }
    });
  }

  etiquetaRol(rol: Rol): string {
    return this.roles.find(r => r.id === rol)?.label ?? rol;
  }

  cambiarRol(u: UsuarioAdmin, select: HTMLSelectElement): void {
    const nuevo = select.value as Rol;
    if (nuevo === u.rol) return;
    if (nuevo === 'ADMIN' &&
        !confirm(`¿Darle acceso de administrador a ${u.nombre}? Va a poder editar eventos, ver compras y cambiar roles.`)) {
      select.value = u.rol;
      return;
    }

    this.guardandoId.set(u.id);
    this.mensaje.set(null);
    this.adminService.cambiarRol(u.id, nuevo).subscribe({
      next: (actualizado) => {
        this.usuarios.update(us => us.map(x => x.id === u.id ? { ...x, rol: actualizado.rol } : x));
        this.mensaje.set({ ok: true, texto: `${u.nombre} ahora es ${this.etiquetaRol(actualizado.rol)}.` });
        this.guardandoId.set(null);
      },
      error: (err) => {
        select.value = u.rol;
        this.mensaje.set({ ok: false, texto: err?.error?.message || 'No se pudo cambiar el rol.' });
        this.guardandoId.set(null);
      }
    });
  }

  formatFecha(fecha: string | null): string {
    return fecha ? new Date(fecha).toLocaleDateString('es-AR') : '—';
  }
}
