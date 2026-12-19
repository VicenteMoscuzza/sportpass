import { Component, ElementRef, OnDestroy, OnInit, computed, effect, inject, signal, untracked, viewChild } from '@angular/core';
import QrScanner from 'qr-scanner';
import {
  Contador, ControlService, EventoControl, ResultadoControl, Validacion
} from '../../../core/services/control.service';
import { NavbarComponent } from '../../../shared/navbar/navbar.component';

type Tono = 'ok' | 'error' | 'aviso';

interface Escaneo extends Validacion {
  /** Para el historial: hora local en que se escaneó. */
  hora: Date;
  tono: Tono;
}

/** Cuánto queda en pantalla el resultado antes de volver a escanear. */
const DURACION_OK_MS = 2200;
const DURACION_ERROR_MS = 4000;
/** El mismo QR frente a la cámara se ignora durante este tiempo (evita la doble lectura). */
const MISMO_CODIGO_MS = 4000;
const HISTORIAL_MAX = 20;
/** Cada cuánto se actualiza el contador con lo que validan las otras puertas. */
const REFRESCO_CONTADOR_MS = 20000;

/**
 * Control de ingreso: se elige el evento, se escanean los QR con la cámara y
 * cada resultado se muestra a pantalla completa (verde, rojo o ámbar) unos segundos.
 * El backend decide todo; esta pantalla solo muestra y evita lecturas repetidas.
 */
@Component({
  selector: 'app-control',
  standalone: true,
  imports: [NavbarComponent],
  templateUrl: './control.component.html',
  styleUrls: ['./control.component.scss']
})
export class ControlComponent implements OnInit, OnDestroy {
  private controlService = inject(ControlService);

  // ---- elegir evento
  readonly eventos = signal<EventoControl[]>([]);
  readonly cargandoEventos = signal(true);
  readonly errorEventos = signal<string | null>(null);
  readonly evento = signal<EventoControl | null>(null);

  // ---- escaneo
  readonly contador = signal<Contador | null>(null);
  readonly resultado = signal<Escaneo | null>(null);
  readonly historial = signal<Escaneo[]>([]);
  readonly validando = signal(false);
  readonly errorCamara = signal<string | null>(null);
  readonly camaraActiva = signal(false);
  readonly sonido = signal(true);

  readonly porcentaje = computed(() => {
    const c = this.contador();
    return c && c.vendidas > 0 ? Math.round((c.ingresadas / c.vendidas) * 100) : 0;
  });

  private readonly video = viewChild<ElementRef<HTMLVideoElement>>('video');
  private scanner: QrScanner | null = null;
  private ultimoCodigo = '';
  private ultimoCodigoEn = 0;
  private timerResultado: ReturnType<typeof setTimeout> | null = null;
  private timerContador: ReturnType<typeof setInterval> | null = null;
  private audio: AudioContext | null = null;

  constructor() {
    // El <video> aparece recién cuando se elige un evento: ahí se prende la cámara.
    effect(() => {
      const video = this.video()?.nativeElement;
      if (video && this.evento() && !this.scanner) {
        untracked(() => this.iniciarCamara(video));
      }
    });
  }

  ngOnInit(): void {
    this.controlService.getEventos().subscribe({
      next: (eventos) => {
        this.eventos.set(eventos);
        this.cargandoEventos.set(false);
      },
      error: () => {
        this.errorEventos.set('No se pudieron cargar los eventos.');
        this.cargandoEventos.set(false);
      }
    });
  }

  ngOnDestroy(): void {
    this.detenerTodo();
    this.audio?.close();
  }

  // ------------------------------------------------------------------ evento

  elegir(e: EventoControl): void {
    this.evento.set(e);
    this.contador.set({ ingresadas: e.ingresadas, vendidas: e.vendidas });
    this.historial.set([]);
    this.resultado.set(null);
    this.timerContador = setInterval(() => this.refrescarContador(), REFRESCO_CONTADOR_MS);
    // El primer gesto del usuario habilita el audio en los navegadores móviles.
    this.prepararAudio();
  }

  cambiarEvento(): void {
    this.detenerTodo();
    this.evento.set(null);
    this.errorCamara.set(null);
    // Al volver al listado se ven los contadores actualizados.
    this.controlService.getEventos().subscribe({ next: (eventos) => this.eventos.set(eventos) });
  }

  private refrescarContador(): void {
    const e = this.evento();
    if (!e) return;
    this.controlService.getContador(e.id).subscribe({ next: (c) => this.contador.set(c) });
  }

  // ------------------------------------------------------------------ cámara

  private async iniciarCamara(video: HTMLVideoElement): Promise<void> {
    this.errorCamara.set(null);

    if (!window.isSecureContext) {
      this.errorCamara.set(
        'El navegador solo permite usar la cámara en sitios con HTTPS (o en localhost). ' +
        'Mientras tanto podés ingresar los códigos a mano.');
      return;
    }

    this.scanner = new QrScanner(video, (r) => this.alLeer(r.data), {
      returnDetailedScanResult: true,
      preferredCamera: 'environment',
      highlightScanRegion: true,
      highlightCodeOutline: true,
      maxScansPerSecond: 8
    });

    try {
      await this.scanner.start();
      this.camaraActiva.set(true);
    } catch (err) {
      this.camaraActiva.set(false);
      const texto = String(err ?? '');
      this.errorCamara.set(/camera not found|no camera/i.test(texto)
        ? 'No encontramos una cámara en este dispositivo. Podés ingresar los códigos a mano.'
        : 'No pudimos acceder a la cámara. Revisá que el navegador tenga permiso y recargá la página.');
    }
  }

  reintentarCamara(): void {
    this.scanner?.destroy();
    this.scanner = null;
    const video = this.video()?.nativeElement;
    if (video) this.iniciarCamara(video);
  }

  private detenerTodo(): void {
    this.scanner?.destroy();
    this.scanner = null;
    this.camaraActiva.set(false);
    if (this.timerResultado) clearTimeout(this.timerResultado);
    if (this.timerContador) clearInterval(this.timerContador);
    this.timerResultado = null;
    this.timerContador = null;
  }

  // ------------------------------------------------------------------ validar

  private alLeer(codigo: string): void {
    codigo = codigo.trim();
    if (!codigo || this.validando() || this.resultado()) return;

    const ahora = Date.now();
    if (codigo === this.ultimoCodigo && ahora - this.ultimoCodigoEn < MISMO_CODIGO_MS) return;
    this.ultimoCodigo = codigo;
    this.ultimoCodigoEn = ahora;

    this.validar(codigo);
  }

  ingresarManual(input: HTMLInputElement): void {
    const codigo = input.value.trim();
    if (!codigo || this.validando()) return;
    this.prepararAudio();
    this.cerrarResultado();
    input.value = '';
    this.validar(codigo);
  }

  private validar(codigo: string): void {
    const e = this.evento();
    if (!e) return;

    this.validando.set(true);
    this.controlService.validar(codigo, e.id).subscribe({
      next: (v) => {
        this.validando.set(false);
        this.mostrar({ ...v, hora: new Date(), tono: this.tono(v.resultado) });
        this.contador.set(v.contador);
      },
      error: (err) => {
        this.validando.set(false);
        // Sin conexión o error del servidor: se muestra en rojo y NO se deja pasar.
        this.mostrar({
          resultado: 'INEXISTENTE',
          titulo: err?.status === 0 ? 'Sin conexión' : 'No se pudo validar',
          detalle: err?.error?.message || 'Probá de nuevo. Si sigue fallando, controlá la entrada a mano.',
          codigo, zona: null, lugar: null, titular: null, ingresadaEn: null, ingresadaPor: null,
          contador: this.contador() ?? { ingresadas: 0, vendidas: 0 },
          hora: new Date(),
          tono: 'error'
        });
        // Que el mismo QR se pueda reintentar enseguida.
        this.ultimoCodigo = '';
      }
    });
  }

  private mostrar(escaneo: Escaneo): void {
    this.resultado.set(escaneo);
    this.historial.update(h => [escaneo, ...h].slice(0, HISTORIAL_MAX));
    this.avisar(escaneo.tono);

    if (this.timerResultado) clearTimeout(this.timerResultado);
    this.timerResultado = setTimeout(
      () => this.cerrarResultado(),
      escaneo.tono === 'ok' ? DURACION_OK_MS : DURACION_ERROR_MS);
  }

  /** Tocar el resultado lo cierra antes de tiempo (para seguir con la fila). */
  cerrarResultado(): void {
    if (this.timerResultado) clearTimeout(this.timerResultado);
    this.timerResultado = null;
    this.resultado.set(null);
  }

  private tono(r: ResultadoControl): Tono {
    if (r === 'VALIDA') return 'ok';
    if (r === 'OTRO_EVENTO') return 'aviso';
    return 'error';
  }

  // ------------------------------------------------------------------ vibración y sonido

  private avisar(tono: Tono): void {
    navigator.vibrate?.(tono === 'ok' ? 80 : [120, 80, 120, 80, 120]);
    if (!this.sonido() || !this.audio) return;

    // Agudo y corto si pasa; dos tonos graves si no.
    const notas = tono === 'ok' ? [[1320, 0, 0.12]] : [[220, 0, 0.18], [180, 0.22, 0.25]];
    const t0 = this.audio.currentTime;
    for (const [frecuencia, inicio, duracion] of notas) {
      const osc = this.audio.createOscillator();
      const gain = this.audio.createGain();
      osc.type = tono === 'ok' ? 'sine' : 'square';
      osc.frequency.value = frecuencia;
      gain.gain.setValueAtTime(0.15, t0 + inicio);
      gain.gain.exponentialRampToValueAtTime(0.001, t0 + inicio + duracion);
      osc.connect(gain).connect(this.audio.destination);
      osc.start(t0 + inicio);
      osc.stop(t0 + inicio + duracion);
    }
  }

  private prepararAudio(): void {
    try {
      this.audio ??= new AudioContext();
      if (this.audio.state === 'suspended') this.audio.resume();
    } catch {
      this.audio = null;
    }
  }

  toggleSonido(): void {
    this.sonido.update(s => !s);
    if (this.sonido()) this.prepararAudio();
  }

  // ------------------------------------------------------------------ formato

  formatFecha(fecha: string): string {
    return new Date(fecha).toLocaleString('es-AR', {
      weekday: 'short', day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit'
    });
  }

  formatHora(fecha: Date | string): string {
    return new Date(fecha).toLocaleTimeString('es-AR', { hour: '2-digit', minute: '2-digit', second: '2-digit' });
  }

  esHoy(fecha: string): boolean {
    return new Date(fecha).toDateString() === new Date().toDateString();
  }
}
