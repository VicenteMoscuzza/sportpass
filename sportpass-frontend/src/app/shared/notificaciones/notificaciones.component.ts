import { Component, DestroyRef, ElementRef, HostListener, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Router } from '@angular/router';
import { interval } from 'rxjs';
import { Notificacion, NotificacionesService, TipoNotificacion } from '../../core/services/notificaciones.service';

/** Cada cuánto se buscan notificaciones nuevas mientras la página está abierta. */
const REFRESCO_MS = 60_000;

const ICONOS: Record<TipoNotificacion, string> = {
  COMPRA_APROBADA: '✓',
  PAGO_RECHAZADO: '✕',
  RESERVA_VENCIDA: '⏱',
  EVENTO_CANCELADO: '✕',
  EVENTO_POSTERGADO: '⏸',
  EVENTO_REACTIVADO: '↺',
  EVENTO_REPROGRAMADO: '📅'
};

/** Campanita del header con las notificaciones del usuario. */
@Component({
  selector: 'app-notificaciones',
  standalone: true,
  templateUrl: './notificaciones.component.html',
  styleUrls: ['./notificaciones.component.scss']
})
export class NotificacionesComponent implements OnInit {
  private service = inject(NotificacionesService);
  private router = inject(Router);
  private host: ElementRef<HTMLElement> = inject(ElementRef);
  private destroyRef = inject(DestroyRef);

  readonly items = this.service.items;
  readonly noLeidas = this.service.noLeidas;
  readonly abierto = signal(false);

  ngOnInit(): void {
    this.service.refrescar();
    interval(REFRESCO_MS)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(() => {
        if (document.visibilityState === 'visible') this.service.refrescar();
      });
  }

  toggle(): void {
    this.abierto.update(a => !a);
    if (this.abierto()) this.service.refrescar();
  }

  abrir(n: Notificacion): void {
    this.service.marcarLeida(n);
    this.abierto.set(false);
    if (n.link) this.router.navigateByUrl(n.link);
  }

  marcarTodas(): void {
    this.service.marcarTodasLeidas();
  }

  icono(n: Notificacion): string {
    return n.tipo ? ICONOS[n.tipo] : '•';
  }

  esError(n: Notificacion): boolean {
    return n.tipo === 'PAGO_RECHAZADO' || n.tipo === 'EVENTO_CANCELADO';
  }

  esExito(n: Notificacion): boolean {
    return n.tipo === 'COMPRA_APROBADA' || n.tipo === 'EVENTO_REACTIVADO';
  }

  /** "hace 5 min", "hace 2 h", "ayer", "12/11". */
  hace(fecha: string): string {
    const minutos = Math.floor((Date.now() - new Date(fecha).getTime()) / 60_000);
    if (minutos < 1) return 'recién';
    if (minutos < 60) return `hace ${minutos} min`;
    const horas = Math.floor(minutos / 60);
    if (horas < 24) return `hace ${horas} h`;
    if (horas < 48) return 'ayer';
    const dias = Math.floor(horas / 24);
    if (dias < 7) return `hace ${dias} días`;
    return new Date(fecha).toLocaleDateString('es-AR', { day: 'numeric', month: 'numeric' });
  }

  @HostListener('document:click', ['$event'])
  onDocumentClick(event: MouseEvent): void {
    if (this.abierto() && !this.host.nativeElement.contains(event.target as Node)) this.abierto.set(false);
  }

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (!this.abierto()) return;
    this.abierto.set(false);
    this.host.nativeElement.querySelector<HTMLButtonElement>('.bell')?.focus();
  }
}
