import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { AdminService, CompraAdmin } from '../../../core/services/admin.service';
import { EstadoCompra } from '../../../core/services/compra.service';
import { NavbarComponent } from '../../../shared/navbar/navbar.component';

type FiltroEstado = 'todas' | EstadoCompra;

@Component({
  selector: 'app-admin-compras',
  standalone: true,
  imports: [RouterLink, NavbarComponent],
  templateUrl: './admin-compras.component.html',
  styleUrls: ['../admin.scss', './admin-compras.component.scss']
})
export class AdminComprasComponent implements OnInit {
  private adminService = inject(AdminService);
  private route = inject(ActivatedRoute);

  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly filtro = signal<FiltroEstado>('todas');
  readonly busqueda = signal('');
  readonly abierta = signal<number | null>(null);
  private readonly compras = signal<CompraAdmin[]>([]);

  readonly filtros: { id: FiltroEstado; label: string }[] = [
    { id: 'todas', label: 'Todas' },
    { id: 'APROBADA', label: 'Aprobadas' },
    { id: 'PENDIENTE', label: 'Pendientes' },
    { id: 'RECHAZADA', label: 'Rechazadas' },
    { id: 'EXPIRADA', label: 'Vencidas' }
  ];

  readonly conteo = computed(() => {
    const c: Record<FiltroEstado, number> = { todas: 0, APROBADA: 0, PENDIENTE: 0, RECHAZADA: 0, EXPIRADA: 0 };
    for (const compra of this.compras()) {
      c[compra.estado]++;
      c.todas++;
    }
    return c;
  });

  readonly stats = computed(() => {
    const aprobadas = this.compras().filter(c => c.estado === 'APROBADA');
    return {
      recaudado: aprobadas.reduce((total, c) => total + (c.total ?? 0), 0),
      entradas: aprobadas.reduce((total, c) => total + c.entradas.length, 0),
      aprobadas: aprobadas.length
    };
  });

  readonly visibles = computed(() => {
    const filtro = this.filtro();
    const q = this.busqueda().trim().toLowerCase();
    return this.compras().filter(c =>
      (filtro === 'todas' || c.estado === filtro) &&
      (!q ||
        String(c.id) === q.replace('#', '') ||
        c.usuarioEmail.toLowerCase().includes(q) ||
        c.usuarioNombre.toLowerCase().includes(q) ||
        this.evento(c).toLowerCase().includes(q)));
  });

  ngOnInit(): void {
    // Desde Usuarios se llega con ?q=email para ver las compras de esa persona.
    this.busqueda.set(this.route.snapshot.queryParamMap.get('q') ?? '');

    this.adminService.getCompras().subscribe({
      next: (compras) => {
        this.compras.set(compras);
        this.loading.set(false);
      },
      error: () => {
        this.error.set('No se pudieron cargar las compras.');
        this.loading.set(false);
      }
    });
  }

  toggle(id: number): void {
    this.abierta.update(actual => (actual === id ? null : id));
  }

  evento(c: CompraAdmin): string {
    return c.entradas[0]?.eventoNombre ?? '—';
  }

  claseEstado(estado: EstadoCompra): string {
    switch (estado) {
      case 'APROBADA': return 'ok';
      case 'PENDIENTE': return 'warn';
      case 'RECHAZADA': return 'error';
      default: return '';
    }
  }

  textoEstado(estado: EstadoCompra): string {
    return { APROBADA: 'Aprobada', PENDIENTE: 'Pendiente', RECHAZADA: 'Rechazada', EXPIRADA: 'Vencida' }[estado];
  }

  formatFechaHora(fecha: string): string {
    const d = new Date(fecha);
    return `${d.toLocaleDateString('es-AR')} ${d.toLocaleTimeString('es-AR', { hour: '2-digit', minute: '2-digit' })}`;
  }

  formatPrecio(precio: number | null): string {
    if (precio == null) return '—';
    return new Intl.NumberFormat('es-AR', {
      style: 'currency', currency: 'ARS', maximumFractionDigits: 0
    }).format(precio);
  }
}
