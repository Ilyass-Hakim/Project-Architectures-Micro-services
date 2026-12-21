import { Routes } from '@angular/router';
import { homeRedirect, roleGuard } from './core/role.guard';
import { ClientSpace } from './client/client-space';
import { AdvisorRequests } from './advisor/advisor-requests';
import { AdvisorDashboard } from './advisor/advisor-dashboard';
import { NoAccess } from './no-access';

export const routes: Routes = [
  { path: '', pathMatch: 'full', canActivate: [homeRedirect], component: NoAccess },
  { path: 'client', canActivate: [roleGuard('CLIENT')], component: ClientSpace },
  { path: 'advisor/requests', canActivate: [roleGuard('ADVISOR')], component: AdvisorRequests },
  { path: 'advisor/dashboard', canActivate: [roleGuard('ADVISOR')], component: AdvisorDashboard },
  { path: '**', redirectTo: '' }
];
