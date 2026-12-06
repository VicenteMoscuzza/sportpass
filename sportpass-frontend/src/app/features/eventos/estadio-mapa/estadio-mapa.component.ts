import { Component, computed, input, output } from '@angular/core';
import { AsientoInfo, UbicacionZona, ZonaInfo } from '../../../core/services/eventos.service';

export interface PalcoMapa {
  palco: string;
  asientos: AsientoInfo[];
}

type Sector = 'NORTE' | 'SUR' | 'OESTE' | 'ESTE';

interface SectorDibujo {
  sector: Sector;
  puntos: string;
  labelX: number;
  labelY: number;
  rotacion: number;
}

interface CeldaPalco {
  palco: string;
  y: number;
  alto: number;
  libres: number;
  asientos: { id: number; x: number; ocupado: boolean }[];
}

/**
 * Mapa del estadio (SVG) para elegir entradas. La cancha va vertical: los arcos quedan al norte y al sur.
 * Cada zona se dibuja según su `ubicacion`; los palcos VIP son una franja sobre el lateral oeste y,
 * cuando se pasan `palcos`, se dibujan uno por uno con un punto por asiento.
 */
@Component({
  selector: 'app-estadio-mapa',
  standalone: true,
  templateUrl: './estadio-mapa.component.html',
  styleUrls: ['./estadio-mapa.component.scss']
})
export class EstadioMapaComponent {
  readonly zonas = input.required<ZonaInfo[]>();
  readonly zonaSeleccionadaId = input<number | null>(null);
  /** Palcos con sus asientos; solo cuando la zona elegida es de palcos y ya se cargaron. */
  readonly palcos = input<PalcoMapa[]>([]);
  readonly asientoSeleccionadoId = input<number | null>(null);

  readonly zonaClick = output<ZonaInfo>();
  readonly palcoClick = output<string>();

  // Geometría (viewBox 0 0 480 600)
  readonly cancha = { x: 160, y: 170, ancho: 160, alto: 260 };
  readonly franjaPalcos = { x: 10, y: 170, ancho: 40, alto: 260 };

  private readonly sectores: SectorDibujo[] = [
    { sector: 'NORTE', puntos: '128,62 352,62 322,156 158,156', labelX: 240, labelY: 106, rotacion: 0 },
    { sector: 'SUR', puntos: '158,444 322,444 352,538 128,538', labelX: 240, labelY: 488, rotacion: 0 },
    { sector: 'OESTE', puntos: '62,150 146,172 146,428 62,450', labelX: 104, labelY: 300, rotacion: -90 },
    { sector: 'ESTE', puntos: '334,172 418,150 418,450 334,428', labelX: 376, labelY: 300, rotacion: 90 }
  ];

  /** Cada sector con la zona que lo ocupa (o null si en ese estadio no se vende). */
  readonly sectoresDibujo = computed(() => this.sectores.map(s => ({
    ...s,
    zona: this.zonaEn(s.sector)
  })));

  readonly zonaPalcos = computed(() => this.zonas().find(z => z.ubicacion === 'PALCOS') ?? null);

  readonly hayMapa = computed(() => this.zonas().some(z => !!z.ubicacion));

  readonly celdasPalco = computed<CeldaPalco[]>(() => {
    const palcos = this.palcos();
    if (!palcos.length) return [];
    const { x, y, ancho, alto } = this.franjaPalcos;
    const paso = alto / palcos.length;
    return palcos.map((p, i) => {
      const separacion = ancho / (p.asientos.length + 1);
      return {
        palco: p.palco,
        y: y + i * paso + 0.5,
        alto: Math.max(paso - 1, 2),
        libres: p.asientos.filter(a => !a.ocupado).length,
        asientos: p.asientos.map((a, j) => ({ id: a.id, x: x + separacion * (j + 1), ocupado: a.ocupado }))
      };
    });
  });

  /** Palco del asiento elegido, para resaltarlo. */
  readonly palcoSeleccionado = computed(() => {
    const id = this.asientoSeleccionadoId();
    if (id == null) return null;
    return this.palcos().find(p => p.asientos.some(a => a.id === id))?.palco ?? null;
  });

  /** Texto que explica dónde queda lo elegido. */
  readonly descripcion = computed(() => {
    const zona = this.zonas().find(z => z.id === this.zonaSeleccionadaId());
    if (!zona) return null;

    const base = DESCRIPCIONES[zona.ubicacion ?? ''] ?? 'Zona sin ubicación en el mapa';
    const id = this.asientoSeleccionadoId();
    if (id != null) {
      for (const p of this.palcos()) {
        const asiento = p.asientos.find(a => a.id === id);
        if (asiento) return { zona: zona.zonaNombre, detalle: `${base} · Palco ${p.palco}, asiento ${asiento.numero}` };
      }
    }
    return { zona: zona.zonaNombre, detalle: base };
  });

  esSeleccionada(zona: ZonaInfo | null): boolean {
    return !!zona && zona.id === this.zonaSeleccionadaId();
  }

  agotada(zona: ZonaInfo | null): boolean {
    return !!zona && zona.capacidadDisponible <= 0;
  }

  clickZona(zona: ZonaInfo | null): void {
    if (zona && !this.agotada(zona)) this.zonaClick.emit(zona);
  }

  teclaZona(event: KeyboardEvent, zona: ZonaInfo | null): void {
    if (event.key === 'Enter' || event.key === ' ') {
      event.preventDefault();
      this.clickZona(zona);
    }
  }

  clickPalco(celda: CeldaPalco, event: Event): void {
    event.stopPropagation();
    this.palcoClick.emit(celda.palco);
  }

  formatPrecio(precio: number): string {
    return new Intl.NumberFormat('es-AR', {
      style: 'currency', currency: 'ARS', maximumFractionDigits: 0
    }).format(precio);
  }

  private zonaEn(sector: Sector): ZonaInfo | null {
    const zonas = this.zonas();
    return zonas.find(z => z.ubicacion === sector)
      ?? ((sector === 'NORTE' || sector === 'SUR') ? zonas.find(z => z.ubicacion === 'CABECERAS') : undefined)
      ?? null;
  }
}

const DESCRIPCIONES: Record<UbicacionZona | string, string> = {
  NORTE: 'Cabecera norte, detrás del arco',
  SUR: 'Cabecera sur, detrás del arco',
  CABECERAS: 'Detrás de los arcos, en las cabeceras norte y sur',
  OESTE: 'Lateral oeste, a lo largo de la cancha',
  ESTE: 'Lateral este, a lo largo de la cancha',
  PALCOS: 'Palcos sobre el lateral oeste, a la altura de la mitad de cancha'
};
