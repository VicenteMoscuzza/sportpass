import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { EventosService, Evento } from '../../../core/services/eventos.service';
import { NavbarComponent } from '../../../shared/navbar/navbar.component';

type Filtro = 'proximos' | 'pasados' | 'cancelados' | 'todos';

@Component({
  selector: 'app-admin-eventos',
  standalone: true,
  imports: [RouterLink, NavbarComponent],
  templateUrl: './admin-eventos.component.html',
  styleUrls: ['../admin.scss', './admin-eventos.component.scss']
})
export class AdminEventosComponent implements OnInit {
  private eventosService = inject(EventosService);
  private router = inject(Router);

  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly procesando = signal<number | null>(null);
  readonly filtro = signal<Filtro>('proximos');
  readonly busqueda = signal('');
  private readonly eventos = signal<Evento[]>([]);

  readonly filtros: { id: Filtro; label: string }[] = [
    { id: 'proximos', label: 'Próximos' },
    { id: 'pasados', label: 'Pasados' },
    { id: 'cancelados', label: 'Cancelados' },
    { id: 'todos', label: 'Todos' }
  ];

  readonly conteo = computed(() => {
    const c: Record<Filtro, number> = { proximos: 0, pasados: 0, cancelados: 0, todos: 0 };
    for (const e of this.eventos()) {
      c[this.categoria(e)]++;
      c.todos++;
    }
    return c;
  });

  readonly visibles = computed(() => {
    const filtro = this.filtro();
    const q = this.busqueda().trim().toLowerCase();
    const lista = this.eventos().filter(e =>
      (filtro === 'todos' || this.categoria(e) === filtro) &&
      (!q || e.nombre.toLowerCase().includes(q) || e.estadioNombre.toLowerCase().includes(q)));
    // Los pasados, del más reciente al más viejo; el resto, del más próximo al más lejano.
    return filtro === 'pasados' ? [...lista].reverse() : lista;
  });

  ngOnInit(): void {
    this.cargar();
  }

  cargar(): void {
    this.loading.set(true);
    this.error.set(null);
    this.eventosService.getEventosAdmin().subscribe({
      next: (eventos) => {
        this.eventos.set(eventos);
        this.loading.set(false);
      },
      error: () => {
        this.error.set('No se pudieron cargar los eventos.');
        this.loading.set(false);
      }
    });
  }

  nuevo(): void {
    this.router.navigate(['/admin/eventos/nuevo']);
  }

  editar(id: number): void {
    this.router.navigate(['/admin/eventos', id, 'editar']);
  }

  cancelar(e: Evento): void {
    const vendidas = e.entradasVendidas ?? 0;
    const aviso = vendidas > 0
      ? `\n\nTiene ${vendidas} entradas vendidas. Cancelar el evento NO reembolsa los pagos automáticamente.`
      : '';
    if (!confirm(`¿Cancelar "${e.nombre}"? Deja de aparecer en la cartelera y no se puede comprar.${aviso}`)) return;

    this.procesando.set(e.id);
    this.eventosService.eliminarEvento(e.id).subscribe({
      next: () => { this.procesando.set(null); this.cargar(); },
      error: () => { this.procesando.set(null); this.error.set('No se pudo cancelar el evento.'); }
    });
  }

  reactivar(e: Evento): void {
    if (!confirm(`¿Reactivar "${e.nombre}"? Vuelve a la cartelera y a estar a la venta.`)) return;

    this.procesando.set(e.id);
    this.eventosService.actualizarEvento(e.id, { estado: 'ACTIVO' }).subscribe({
      next: () => { this.procesando.set(null); this.cargar(); },
      error: () => { this.procesando.set(null); this.error.set('No se pudo reactivar el evento.'); }
    });
  }

  esPasado(e: Evento): boolean {
    return new Date(e.fecha).getTime() <= Date.now();
  }

  claseEstado(estado: string): string {
    switch (estado) {
      case 'ACTIVO': return 'ok';
      case 'POSTERGADO': return 'warn';
      case 'CANCELADO': return 'error';
      default: return '';
    }
  }

  formatFechaHora(fecha: string): string {
    const d = new Date(fecha);
    return `${d.toLocaleDateString('es-AR')} ${d.toLocaleTimeString('es-AR', { hour: '2-digit', minute: '2-digit' })}`;
  }

  private categoria(e: Evento): Exclude<Filtro, 'todos'> {
    if (e.estado === 'CANCELADO') return 'cancelados';
    return this.esPasado(e) ? 'pasados' : 'proximos';
  }
}
