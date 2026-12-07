import { Component, ElementRef, HostListener, computed, inject, signal, viewChild } from '@angular/core';
import { Router } from '@angular/router';
import { Evento, EventosService } from '../../core/services/eventos.service';

const MAX_RESULTADOS = 6;

/** Minúsculas y sin tildes, para que "condores" encuentre "Cóndores". */
function normalizar(texto: string): string {
  return texto.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase();
}

/**
 * Buscador de eventos del header: busca por equipo, estadio, ciudad o fecha del torneo
 * entre los próximos eventos. Se maneja con teclado (↑ ↓ Enter Esc) y "/" lo enfoca.
 */
@Component({
  selector: 'app-buscador',
  standalone: true,
  templateUrl: './buscador.component.html',
  styleUrls: ['./buscador.component.scss']
})
export class BuscadorComponent {
  private eventosService = inject(EventosService);
  private router = inject(Router);
  private host: ElementRef<HTMLElement> = inject(ElementRef);
  private readonly input = viewChild<ElementRef<HTMLInputElement>>('input');

  readonly texto = signal('');
  readonly abierto = signal(false);
  /** En pantallas chicas el buscador arranca como un ícono. */
  readonly expandido = signal(false);
  readonly activo = signal(0);
  readonly cargando = signal(false);
  private readonly eventos = signal<Evento[] | null>(null);

  readonly resultados = computed(() => {
    const q = normalizar(this.texto().trim());
    const eventos = this.eventos() ?? [];
    if (!q) return [];
    const palabras = q.split(/\s+/);
    return eventos
      .filter(e => {
        const texto = normalizar(`${e.nombre} ${e.estadioNombre} ${e.estadioCiudad} ${e.descripcion ?? ''}`);
        return palabras.every(p => texto.includes(p));
      })
      .slice(0, MAX_RESULTADOS);
  });

  /** Los eventos se piden la primera vez que se usa el buscador. */
  cargar(): void {
    this.abierto.set(true);
    if (this.eventos() !== null || this.cargando()) return;
    this.cargando.set(true);
    this.eventosService.getProximosEventos().subscribe({
      next: (eventos) => { this.eventos.set(eventos); this.cargando.set(false); },
      error: () => { this.eventos.set([]); this.cargando.set(false); }
    });
  }

  onInput(valor: string): void {
    this.texto.set(valor);
    this.activo.set(0);
    this.abierto.set(true);
  }

  onKeydown(event: KeyboardEvent): void {
    const total = this.resultados().length;
    switch (event.key) {
      case 'ArrowDown':
        event.preventDefault();
        if (total) this.activo.set((this.activo() + 1) % total);
        break;
      case 'ArrowUp':
        event.preventDefault();
        if (total) this.activo.set((this.activo() - 1 + total) % total);
        break;
      case 'Enter': {
        const evento = this.resultados()[this.activo()];
        if (evento) this.ir(evento);
        break;
      }
      case 'Escape':
        this.cerrar();
        this.input()?.nativeElement.blur();
        break;
    }
  }

  ir(evento: Evento): void {
    this.cerrar();
    this.texto.set('');
    this.router.navigate(['/eventos', evento.id]);
  }

  expandir(): void {
    this.expandido.set(true);
    setTimeout(() => this.input()?.nativeElement.focus());
  }

  cerrar(): void {
    this.abierto.set(false);
    this.expandido.set(false);
  }

  formatFecha(fecha: string): string {
    const d = new Date(fecha);
    const dia = d.toLocaleDateString('es-AR', { weekday: 'short', day: 'numeric', month: 'short' });
    const hora = d.toLocaleTimeString('es-AR', { hour: '2-digit', minute: '2-digit' });
    return `${dia} · ${hora}hs`;
  }

  @HostListener('document:click', ['$event'])
  onDocumentClick(event: MouseEvent): void {
    if (!this.host.nativeElement.contains(event.target as Node)) this.cerrar();
  }

  /** "/" enfoca el buscador (salvo que ya se esté escribiendo en otro campo). */
  @HostListener('document:keydown', ['$event'])
  onAtajo(event: KeyboardEvent): void {
    if (event.key !== '/' || event.ctrlKey || event.metaKey || event.altKey) return;
    const target = event.target as HTMLElement;
    if (target.closest('input, textarea, select, [contenteditable="true"]')) return;
    event.preventDefault();
    this.expandir();
  }
}
