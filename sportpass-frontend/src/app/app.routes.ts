import { Routes } from '@angular/router';
import { authGuard } from './core/guards/auth-guard';
import { adminGuard } from './core/guards/admin-guard';
import { staffGuard } from './core/guards/staff-guard';

export const routes: Routes = [
  {
    path: 'auth',
    // El guard "si ya iniciaste sesión, andá al inicio" está en login y registro (auth-routing-module):
    // restablecer contraseña tiene que abrir aunque haya una sesión iniciada.
    loadChildren: () => import('./features/auth/auth-module').then(m => m.AuthModule)
  },
  {
    path: '',
    loadChildren: () => import('./features/dashboard/dashboard-module').then(m => m.DashboardModule),
    canActivate: [authGuard]
  },
  {
    path: 'eventos',
    loadChildren: () => import('./features/eventos/eventos-module').then(m => m.EventosModule),
    canActivate: [authGuard]
  },
  {
    path: 'checkout',
    loadChildren: () => import('./features/checkout/checkout-module').then(m => m.CheckoutModule),
    canActivate: [authGuard]
  },
  {
    path: 'mis-entradas',
    loadChildren: () => import('./features/mis-entradas/mis-entradas-module').then(m => m.MisEntradasModule),
    canActivate: [authGuard]
  },
  {
    path: 'perfil',
    loadChildren: () => import('./features/perfil/perfil-module').then(m => m.PerfilModule),
    canActivate: [authGuard]
  },
  {
    path: 'admin',
    loadChildren: () => import('./features/admin/admin-module').then(m => m.AdminModule),
    canActivate: [authGuard, adminGuard]
  },
  {
    path: 'control',
    loadChildren: () => import('./features/control/control-module').then(m => m.ControlModule),
    canActivate: [authGuard, staffGuard]
  }
];