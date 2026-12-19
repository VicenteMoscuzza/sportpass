import { NgModule } from '@angular/core';
import { ControlRoutingModule } from './control-routing-module';
import { ControlComponent } from './control/control.component';

@NgModule({
  imports: [ControlRoutingModule, ControlComponent]
})
export class ControlModule {}
