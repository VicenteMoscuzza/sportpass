import { NgModule } from '@angular/core';
import { RouterModule, Routes } from '@angular/router';
import { LoginComponent } from './login/login.component';
import { RegisterComponent } from './register/register.component';
import { RecuperarComponent } from './recuperar/recuperar.component';
import { RestablecerComponent } from './restablecer/restablecer.component';
import { redirectIfLoggedGuard } from '../../core/guards/redirect-if-logged-guard';

const routes: Routes = [
  { path: 'login', component: LoginComponent, canActivate: [redirectIfLoggedGuard] },
  { path: 'register', component: RegisterComponent, canActivate: [redirectIfLoggedGuard] },
  { path: 'recuperar', component: RecuperarComponent, canActivate: [redirectIfLoggedGuard] },
  // Sin guard: el link del mail tiene que funcionar aunque haya una sesión iniciada.
  { path: 'restablecer', component: RestablecerComponent },
  { path: '', redirectTo: 'login', pathMatch: 'full' }
];

@NgModule({
  imports: [RouterModule.forChild(routes)],
  exports: [RouterModule]
})
export class AuthRoutingModule {}