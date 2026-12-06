import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AdminService, UsuarioAdmin } from '../../../core/services/admin.service';
import { NavbarComponent } from '../../../shared/navbar/navbar.component';

type FiltroRol = 'todos' | 'USER' | 'ADMIN';

@Component({
  selector: 'app-admin-usuarios',
  standalone: true,
  imports: [RouterLink, NavbarComponent],
  templateUrl: './admin-usuarios.component.html',
  styleUrls: ['../admin.scss', './admin-usuarios.component.scss']
})
export class AdminUsuariosComponent implements OnInit {
  private adminService = inject(AdminService);

  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly filtro = signal<FiltroRol>('todos');
  readonly busqueda = signal('');
  private readonly usuarios = signal<UsuarioAdmin[]>([]);

  readonly filtros: { id: FiltroRol; label: string }[] = [
    { id: 'todos', label: 'Todos' },
    { id: 'USER', label: 'Usuarios' },
    { id: 'ADMIN', label: 'Administradores' }
  ];

  readonly stats = computed(() => {
    const us = this.usuarios();
    return {
      total: us.length,
      admins: us.filter(u => u.rol === 'ADMIN').length,
      conCompras: us.filter(u => u.comprasAprobadas > 0).length
    };
  });

  readonly conteo = computed(() => ({
    todos: this.stats().total,
    ADMIN: this.stats().admins,
    USER: this.stats().total - this.stats().admins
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

  formatFecha(fecha: string | null): string {
    return fecha ? new Date(fecha).toLocaleDateString('es-AR') : '—';
  }
}
