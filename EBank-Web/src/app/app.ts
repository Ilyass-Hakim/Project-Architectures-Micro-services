import { Component, OnInit, computed, inject, signal, viewChild } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';
import { ClientSession } from './core/client-session';
import { shortDate } from './core/format';
import { hasRole, keycloak } from './core/keycloak';
import { Brand } from './shared/brand-mark';
import { Icon } from './shared/icon';
import { Identity } from './shared/identity';
import { Modal } from './shared/modal';
import { ThemeSwitch } from './shared/theme-switch';

interface NavItem { path: string; icon: string; label: string; exact?: boolean }

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, Brand, Icon, Identity, Modal, ThemeSwitch],
  template: `
    <header class="top">
      <div class="mobilebar">
        <a [routerLink]="home"><app-brand /></a>
        <div class="row">
          <app-theme-switch />
          <button type="button" aria-label="Menu" [attr.aria-expanded]="navOpen()" (click)="navOpen.set(!navOpen())"><svg i="menu" [size]="25"></svg></button>
        </div>
      </div>
      <div class="drawer" [class.open]="navOpen()">
        <div class="rail" [class.advisor]="isAdvisor">
          <div class="railLogo">
            <a [routerLink]="home"><app-brand /></a>
            <button type="button" class="mobile" aria-label="Fermer le menu" (click)="navOpen.set(false)"><svg i="x" [size]="17"></svg></button>
          </div>
          <div class="railuser"><app-identity /></div>
          <nav>
            <span class="caption">Navigation</span>
            @for (item of nav; track item.path) {
              <a class="navlink" [class.home]="item.exact" [routerLink]="item.path" routerLinkActive="active" ariaCurrentWhenActive="page"
                 [routerLinkActiveOptions]="{ exact: !!item.exact }">
                <svg [i]="item.icon" [size]="20"></svg><span>{{ item.label }}</span>
              </a>
            }
          </nav>
          <div class="railfoot">
            @if (isClient) {
              <a class="telegramTile" [class.unlinked]="!linkedAt()" routerLink="/client/telegram">
                <svg class="plane" viewBox="0 0 196 88" aria-hidden="true">
                  <defs><linearGradient id="p" x2=".5" y2="1"><stop stop-color="#87c8fe" /><stop offset="1" stop-color="#315bef" /></linearGradient></defs>
                  <path d="M-4 66C28 56 54 89 80 70S58 53 79 73Q100 90 134 44" stroke="#708ce8" stroke-dasharray="4 4" stroke-width="1.5" fill="none" />
                  <path d="m97 33 72-24-25 54-15-19z" fill="#88b3ff" /><path d="m97 33 72-24-47 32z" fill="url(#p)" />
                  <path d="m122 41 4 19 43-51z" fill="#b9d5ff" /><path d="m126 60 6-16 10 6z" fill="#1b50d0" />
                  <path d="m132 44 37-35-18 53z" fill="url(#p)" />
                  <g stroke="#698af6" stroke-width="1.5" stroke-linecap="round"><path d="M76 23h8m-4-4v8M174 57h6m-3-3v6" /></g>
                </svg>
                <strong>Assistant Telegram</strong>
                <span>{{ linkedAt() ? 'Lié le ' + linkedAt() : 'Lier mon compte' }}</span>
              </a>
            }
            <button type="button" class="signout" (click)="logoutModal().show()"><svg i="logout" [size]="17"></svg>Se déconnecter</button>
          </div>
        </div>
        <button type="button" class="shade" aria-label="Masquer le menu" (click)="navOpen.set(false)"></button>
      </div>
    </header>

    <main class="wrap">
      <router-outlet />
      <footer class="between"><span>E-Bank · {{ isAdvisor ? 'Espace conseiller' : 'Espace client' }}</span></footer>
    </main>

    <app-modal #logout title="Se déconnecter">
      <div class="stack">
        <p>Voulez-vous quitter votre espace E-Bank ?</p>
        <div class="line">
          <button type="button" class="danger" (click)="signOut()">Se déconnecter</button>
          <button type="button" class="btn" (click)="logoutModal().close()">Annuler</button>
        </div>
      </div>
    </app-modal>
  `
})
export class App implements OnInit {
  private readonly router = inject(Router);
  private readonly session = inject(ClientSession);

  protected readonly isClient = hasRole('CLIENT');
  protected readonly isAdvisor = hasRole('ADVISOR');
  protected readonly home = this.isAdvisor ? '/advisor/dashboard' : '/client';
  protected readonly navOpen = signal(false);
  protected readonly logoutModal = viewChild.required<Modal>('logout');

  protected readonly nav: NavItem[] = this.isAdvisor
    ? [
        { path: '/advisor/dashboard', icon: 'home', label: 'Tableau de bord', exact: true },
        { path: '/advisor/requests', icon: 'loan', label: 'Demandes de crédit' },
        { path: '/advisor/clients', icon: 'users', label: 'Clients et comptes' },
        { path: '/advisor/transfers', icon: 'transfer', label: 'Virements' },
        { path: '/advisor/statements', icon: 'file', label: 'Relevés' }
      ]
    : this.isClient
      ? [
          { path: '/client', icon: 'home', label: 'Vue d’ensemble', exact: true },
          { path: '/client/accounts', icon: 'wallet', label: 'Mes comptes' },
          { path: '/client/transfers', icon: 'transfer', label: 'Virements' },
          { path: '/client/statements', icon: 'file', label: 'Relevés' },
          { path: '/client/credits', icon: 'loan', label: 'Crédits' },
          { path: '/client/telegram', icon: 'send', label: 'Telegram' }
        ]
      : [];

  protected readonly linkedAt = computed(() => {
    const status = this.session.telegram();
    return status?.linked && status.linkedAt ? shortDate(status.linkedAt) : '';
  });

  ngOnInit() {
    if (this.isClient) this.session.load();
    this.router.events.pipe(filter(event => event instanceof NavigationEnd)).subscribe(() => {
      this.navOpen.set(false);
      window.scrollTo(0, 0);
    });
  }

  protected signOut() {
    keycloak.logout({ redirectUri: window.location.origin });
  }
}
