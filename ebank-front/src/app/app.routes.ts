import { Routes } from '@angular/router';
import { Dashboard } from './pages/dashboard/dashboard';
import { Customers } from './pages/customers/customers';
import { Accounts } from './pages/accounts/accounts';
import { Chat } from './pages/chat/chat';
import { CreditForm } from './pages/credit-form/credit-form';
import { MyCredits } from './pages/my-credits/my-credits';
import { TelegramLink } from './pages/telegram-link/telegram-link';
import { AdvisorCredits } from './pages/advisor-credits/advisor-credits';
import { CreditDashboard } from './pages/credit-dashboard/credit-dashboard';
import { NoAccess } from './pages/no-access/no-access';
import { homeRedirect, roleGuard } from './auth/role.guard';

const client = [roleGuard('CLIENT')];
const advisor = [roleGuard('CONSEILLER')];

export const routes: Routes = [
  { path: '', pathMatch: 'full', canActivate: [homeRedirect], children: [] },

  // Espace client
  { path: 'credits/new', component: CreditForm, canActivate: client, title: 'ebank · Nouvelle demande' },
  { path: 'credits/mine', component: MyCredits, canActivate: client, title: 'ebank · Mes demandes' },
  { path: 'telegram', component: TelegramLink, canActivate: client, title: 'ebank · Lier Telegram' },

  // Espace conseiller
  { path: 'advisor/credits', component: AdvisorCredits, canActivate: advisor, title: 'ebank · Demandes de crédit' },
  { path: 'advisor/dashboard', component: CreditDashboard, canActivate: advisor, title: 'ebank · Tableau de bord crédits' },
  {
    path: 'advisor/operations', canActivate: advisor, title: 'ebank · Opérations en temps réel',
    loadComponent: () => import('./pages/analytics/analytics').then(m => m.Analytics)
  },
  { path: 'overview', component: Dashboard, canActivate: advisor, title: 'ebank · Vue d\'ensemble' },
  { path: 'customers', component: Customers, canActivate: advisor, title: 'ebank · Clients' },
  { path: 'accounts', component: Accounts, canActivate: advisor, title: 'ebank · Comptes' },

  { path: 'chat', component: Chat, title: 'ebank · Assistant' },
  { path: 'no-access', component: NoAccess, title: 'ebank · Accès' },
  { path: '**', redirectTo: '' }
];
