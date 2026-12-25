import { Routes } from '@angular/router';
import { roleGuard } from './guards/role-guard';
import { authenticatedGuard } from './guards/authenticated-guard';
export const routes: Routes = [
  { path: '', redirectTo: 'accounts', pathMatch: 'full' },
  { path: 'accounts', title: 'Comptes · eBank', canActivate: [authenticatedGuard], loadComponent: () => import('./accounts/accounts').then((m) => m.Accounts) },
  { path: 'profile', title: 'Mon profil · eBank', canActivate: [roleGuard('CLIENT')], loadComponent: () => import('./profile/profile').then((m) => m.ProfilePage) },
  { path: 'bot', title: 'Assistant bancaire · eBank', canActivate: [authenticatedGuard], loadComponent: () => import('./bootui/bootui').then((m) => m.Bootui) },
  { path: 'credit', title: 'Mes demandes de crédit · eBank', canActivate: [roleGuard('CLIENT')], loadComponent: () => import('./credit/credit').then((m) => m.Credit) },
  { path: 'telegram', title: 'Telegram · eBank', canActivate: [roleGuard('CLIENT')], loadComponent: () => import('./telegram/telegram').then((m) => m.Telegram) },
  { path: 'notifications', title: 'Notifications · eBank', canActivate: [roleGuard('CLIENT')], loadComponent: () => import('./notifications/notifications').then((m) => m.Notifications) },
  { path: 'advisor', title: 'Suivi des crédits · eBank', canActivate: [roleGuard('CONSEILLER')], loadComponent: () => import('./advisor/advisor').then((m) => m.Advisor) },
  { path: 'access-denied', title: 'Accès refusé · eBank', data: { status: 'forbidden' }, loadComponent: () => import('./error-page/error-page').then((m) => m.ErrorPage) },
  { path: '**', title: 'Page introuvable · eBank', loadComponent: () => import('./error-page/error-page').then((m) => m.ErrorPage) },
];
