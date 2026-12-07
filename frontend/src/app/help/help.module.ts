import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterModule, Routes } from '@angular/router';
import { MatIconModule } from '@angular/material/icon';
import { HelpCenterComponent } from './help-center.component';

const routes: Routes = [
  { path:'', component:HelpCenterComponent },
  { path:':slug', component:HelpCenterComponent },
];

@NgModule({ declarations:[HelpCenterComponent], imports:[CommonModule, FormsModule, MatIconModule, RouterModule.forChild(routes)] })
export class HelpModule {}
