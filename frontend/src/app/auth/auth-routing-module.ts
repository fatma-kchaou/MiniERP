import { NgModule } from '@angular/core';
import { RouterModule, Routes } from '@angular/router';
import { Login } from './login/login';


const routes: Routes = [
  { path: 'login', component: Login },
  // L'inscription publique crée désormais un compte CLIENT (rôle CUSTOMER) : elle se fait dans la boutique.
  // Les comptes employés sont créés par un ADMIN (page Utilisateurs).
  { path: 'register', redirectTo: '/boutique/inscription', pathMatch: 'full' }
];

@NgModule({
  imports: [RouterModule.forChild(routes)],
  exports: [RouterModule]
})
export class AuthRoutingModule { }
