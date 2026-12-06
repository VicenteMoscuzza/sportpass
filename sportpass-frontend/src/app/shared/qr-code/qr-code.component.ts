import { Component, effect, input, signal } from '@angular/core';
import { toDataURL } from 'qrcode';

/** Dibuja un código QR (como imagen) a partir de un texto. */
@Component({
  selector: 'app-qr-code',
  standalone: true,
  template: `
    @if (src()) {
      <img [src]="src()" [width]="size()" [height]="size()" [alt]="alt()" />
    } @else {
      <div class="placeholder" [style.width.px]="size()" [style.height.px]="size()"></div>
    }
  `,
  styles: [`
    :host { display: inline-block; line-height: 0; }
    img { display: block; border-radius: 8px; image-rendering: pixelated; }
    .placeholder { border-radius: 8px; background: var(--border); }
  `]
})
export class QrCodeComponent {
  readonly value = input.required<string>();
  readonly size = input(140);
  readonly alt = input('Código QR');

  readonly src = signal<string | null>(null);

  constructor() {
    effect(() => {
      const value = this.value();
      // Se genera al doble de tamaño para que se vea nítido en pantallas de alta densidad.
      toDataURL(value, {
        width: this.size() * 2,
        margin: 2,
        errorCorrectionLevel: 'M',
        color: { dark: '#0a0a0a', light: '#ffffff' }
      })
        .then((url) => this.src.set(url))
        .catch(() => this.src.set(null));
    });
  }
}
