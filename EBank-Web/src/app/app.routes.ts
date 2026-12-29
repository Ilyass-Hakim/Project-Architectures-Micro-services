import { Routes } from '@angular/router';
import { homeRedirect, roleGuard } from './core/role.guard';
import { ClientSpace } from './client/client-space';
import { AccountDetail } from './client/account-detail';
import { ClientStatements } from './client/client-statements';
import { ClientCredits } from './client/client-credits';
import { ClientTransfers } from './client/client-transfers';
import { TelegramLink } from './client/telegram-link';
import { AdvisorDashboard } from './advisor/advisor-dashboard';
import { AdvisorRequests } from './advisor/advisor-requests';
import { AdvisorClients } from './advisor/advisor-clients';
import { AdvisorStatements } from './advisor/advisor-statements';
import { AdvisorTransfers } from './advisor/advisor-transfers';
import { NoAccess } from './no-access';

export const routes: Routes = [
  { path: '', pathMatch: 'full', canActivate: [homeRedirect], component: NoAccess },
  {
    path: 'client',
    canActivate: [roleGuard('CLIENT')],
    children: [
      { path: '', component: ClientSpace, title: 'E-Bank · Vue d’ensemble' },
      { path: 'accounts', component: AccountDetail, title: 'E-Bank · Mes comptes' },
      { path: 'accounts/:id', component: AccountDetail, title: 'E-Bank · Mes comptes' },
      { path: 'transfers', component: ClientTransfers, title: 'E-Bank · Virements' },
      { path: 'statements', component: ClientStatements, title: 'E-Bank · Relevés de compte' },
      { path: 'credits', component: ClientCredits, title: 'E-Bank · Crédits' },
      { path: 'telegram', component: TelegramLink, title: 'E-Bank · Assistant Telegram' }
    ]
  },
  {
    path: 'advisor',
    canActivate: [roleGuard('ADVISOR')],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
      { path: 'dashboard', component: AdvisorDashboard, title: 'E-Bank · Tableau de bord' },
      { path: 'requests', component: AdvisorRequests, title: 'E-Bank · Demandes de crédit' },
      { path: 'clients', component: AdvisorClients, title: 'E-Bank · Clients et comptes' },
      { path: 'transfers', component: AdvisorTransfers, title: 'E-Bank · Virements' },
      { path: 'statements', component: AdvisorStatements, title: 'E-Bank · Relevés' }
    ]
  },
  { path: '**', redirectTo: '' }
];
