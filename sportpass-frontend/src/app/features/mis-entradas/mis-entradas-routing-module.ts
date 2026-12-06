import { NgModule } from '@angular/core';
import { RouterModule, Routes } from '@angular/router';
import { MisEntradasComponent } from './mis-entradas/mis-entradas.component';

const routes: Routes = [
  { path: '', component: MisEntradasComponent }
];

@NgModule({
  imports: [RouterModule.forChild(routes)],
  exports: [RouterModule]
})
export class MisEntradasRoutingModule {}
