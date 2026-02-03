import { Routes } from '@angular/router';
import { Register as RegisterComponent } from './register/register';
import { PaymentComponent } from './payments/payments';
import { Login } from './login/login';
import { CallbackComponent } from './callback/callback';
import { MusicComponent } from './music/music';
import { GramolaClienteComponent } from './gramola-cliente/gramola-cliente';
import { ResetPasswordComponent } from './reset-password/reset-password';

export const routes: Routes = [
  { path: '', redirectTo: '/register', pathMatch: 'full' },
  { path: 'register', component: RegisterComponent },
  { path: 'payment', component: PaymentComponent },
  { path: 'login', component: Login },
  { path: 'callback', component: CallbackComponent },
  { path: 'music', component: MusicComponent },
  { path: 'reset-password', component: ResetPasswordComponent },
  { path: 'gramola-cliente/:barId', component: GramolaClienteComponent },
  { path: '**', redirectTo: '/register' }
];