import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { hasRole, keycloak } from './core/keycloak';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <header class="topbar">
      <div class="brand">E-Bank</div>
      <nav>
        @if (isClient) {
          <a routerLink="/client" routerLinkActive="active">Mes demandes de crédit</a>
        }
        @if (isAdvisor) {
          <a routerLink="/advisor/requests" routerLinkActive="active">Demandes</a>
          <a routerLink="/advisor/dashboard" routerLinkActive="active">Tableau de bord</a>
        }
      </nav>
      <div class="user">
        <span>{{ name }}</span>
        <span class="role">{{ isAdvisor ? 'Conseiller' : 'Client' }}</span>
        <button class="ghost" (click)="logout()">Déconnexion</button>
      </div>
    </header>
    <main><router-outlet /></main>
  `
})
export class App {
  protected readonly isClient = hasRole('CLIENT');
  protected readonly isAdvisor = hasRole('ADVISOR');
  protected readonly name = (keycloak.tokenParsed?.['name'] as string) ?? keycloak.tokenParsed?.['preferred_username'];

  protected logout() {
    keycloak.logout({ redirectUri: window.location.origin });
  }
}
