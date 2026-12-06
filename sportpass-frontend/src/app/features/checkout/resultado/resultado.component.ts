import { Component, OnDestroy, OnInit } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { CommonModule } from '@angular/common';
import { CompraService, CompraResponse } from '../../../core/services/compra.service';
import { NavbarComponent } from '../../../shared/navbar/navbar.component';
import { QrCodeComponent } from '../../../shared/qr-code/qr-code.component';

@Component({
  selector: 'app-resultado',
  standalone: true,
  imports: [CommonModule, NavbarComponent, QrCodeComponent],
  template: `
    <div class="layout">
      <app-navbar></app-navbar>
      <div class="content">
        <div *ngIf="estado === 'CARGANDO'" class="pending">
          <div class="icon">⏳</div>
          <h1>Verificando tu pago...</h1>
          <p>Estamos confirmando el pago con Mercado Pago.</p>
        </div>
        <div *ngIf="estado === 'APROBADA'" class="success">
          <div class="icon">✓</div>
          <h1>¡Pago aprobado!</h1>
          <p>Tu compra fue procesada correctamente.</p>
          <ul class="entradas" *ngIf="compra?.entradas?.length">
            <li *ngFor="let e of compra!.entradas">
              <app-qr-code [value]="e.codigoQr" [size]="96" [alt]="'Código QR de la entrada ' + e.id" />
              <div>
                <strong>{{ e.zonaNombre }}</strong>
                <span *ngIf="e.fila !== 'GENERAL'"> · Fila {{ e.fila }} · Asiento {{ e.numero }}</span>
                <small>Código: {{ e.codigoQr }}</small>
              </div>
            </li>
          </ul>
          <div class="acciones">
            <button class="primary" (click)="irMisEntradas()">Ver mis entradas</button>
            <button (click)="irInicio()">Volver al inicio</button>
          </div>
        </div>
        <div *ngIf="estado === 'RECHAZADA' || estado === 'EXPIRADA' || estado === 'ERROR'" class="failure">
          <div class="icon">✕</div>
          <h1>{{ estado === 'EXPIRADA' ? 'La reserva venció' : 'Pago no aprobado' }}</h1>
          <p>{{ estado === 'ERROR'
                ? 'No pudimos verificar tu compra.'
                : 'No se realizó ningún cobro. Podés intentarlo de nuevo.' }}</p>
          <button (click)="irInicio()">Volver al inicio</button>
        </div>
        <div *ngIf="estado === 'PENDIENTE'" class="pending">
          <div class="icon">⏳</div>
          <h1>Pago pendiente</h1>
          <p>Tu pago está siendo procesado. Te avisamos cuando se acredite.</p>
          <button (click)="irInicio()">Volver al inicio</button>
        </div>
      </div>
    </div>
  `,
  styles: [`
    .layout { min-height: 100vh; background: var(--bg); color: var(--text); }
    .content { max-width: 480px; margin: 0 auto; padding: 80px 48px; text-align: center; }
    .icon { width: 56px; height: 56px; border-radius: 50%; display: flex; align-items: center; justify-content: center; font-size: 24px; margin: 0 auto 24px; }
    .success .icon { background: var(--accent); color: #0a0a0a; }
    .failure .icon { background: var(--error); color: white; }
    .pending .icon { background: #333; color: var(--text); }
    h1 { font-size: 28px; font-weight: 300; margin-bottom: 8px; }
    p { font-size: 14px; color: var(--text-muted); margin-bottom: 32px; }
    button { background: none; border: 1px solid var(--border); color: var(--text); border-radius: 8px; padding: 12px 28px; font-family: 'DM Sans', sans-serif; font-size: 14px; cursor: pointer; transition: border-color 0.2s; }
    button:hover { border-color: var(--accent); }
    button.primary { background: var(--accent); border-color: var(--accent); color: var(--bg); }
    .acciones { display: flex; gap: 12px; justify-content: center; flex-wrap: wrap; }
    .entradas { list-style: none; padding: 0; margin: 0 0 32px; text-align: left; }
    .entradas li { display: flex; align-items: center; gap: 16px; border: 1px solid var(--border); border-radius: 8px; padding: 12px 16px; margin-bottom: 8px; font-size: 14px; }
    .entradas small { display: block; color: var(--text-muted); margin-top: 4px; font-family: 'DM Mono', monospace; word-break: break-all; }
  `]
})
export class ResultadoComponent implements OnInit, OnDestroy {
  /** El estado sale SIEMPRE del backend (que lo verifica con Mercado Pago), nunca de la URL. */
  estado: 'CARGANDO' | 'ERROR' | CompraResponse['estado'] = 'CARGANDO';
  compra: CompraResponse | null = null;

  private compraId: number | null = null;
  private paymentId: string | null = null;
  private intentos = 0;
  private timer: ReturnType<typeof setTimeout> | null = null;

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private compraService: CompraService
  ) {}

  ngOnInit(): void {
    // Mercado Pago agrega estos parámetros al volver.
    const params = this.route.snapshot.queryParams;
    const ref = Number(params['external_reference']);
    const pago = params['payment_id'] || params['collection_id'];
    this.compraId = Number.isInteger(ref) && ref > 0 ? ref : null;
    this.paymentId = pago && pago !== 'null' ? String(pago) : null;

    if (!this.compraId) {
      this.estado = 'ERROR';
      return;
    }
    this.verificar();
  }

  ngOnDestroy(): void {
    if (this.timer) clearTimeout(this.timer);
  }

  private verificar(): void {
    this.compraService.verificarCompra(this.compraId!, this.paymentId).subscribe({
      next: (compra) => {
        this.compra = compra;
        this.estado = compra.estado;
        if (compra.estado === 'APROBADA') this.compraService.refrescarEntradasProximas();
        // Si sigue pendiente pero hubo un pago, reintentamos unos segundos (puede tardar en acreditarse).
        if (compra.estado === 'PENDIENTE' && this.paymentId && this.intentos++ < 5) {
          this.timer = setTimeout(() => this.verificar(), 3000);
        }
      },
      error: () => (this.estado = 'ERROR')
    });
  }

  irInicio(): void { this.router.navigate(['/']); }
  irMisEntradas(): void { this.router.navigate(['/mis-entradas']); }
}
