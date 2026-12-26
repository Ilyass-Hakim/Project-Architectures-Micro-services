import { Component, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Subscription } from 'rxjs';
import { AnalyticsService } from '../core/analytics.service';
import { Directory } from '../core/directory';
import { amount, clock, delayLabel, errorMessage, shortId, todayLabel } from '../core/format';
import { AccountStats, CreditStats, WindowStats } from '../core/models';
import { MoneyPipe } from '../core/money.pipe';
import { EmptyState } from '../shared/empty-state';
import { Icon } from '../shared/icon';
import { PageTitle } from '../shared/page-title';

interface Minute { time: string; credits: number; debits: number }

@Component({
  selector: 'app-advisor-dashboard',
  imports: [RouterLink, MoneyPipe, EmptyState, Icon, PageTitle],
  template: `
    <app-page-title heading="Tableau de bord" [sub]="today" />
    <div class="stack">
      <section class="panel">
        <div class="between head"><h2>Indicateurs crédit</h2></div>
        <div class="stack">
          <form class="fields" (submit)="applyFilters($event)">
            <label>Déposé entre le<input type="date" name="start" [value]="start()" (input)="start.set(value($event))"></label>
            <label>Et le<input type="date" name="end" [value]="end()" (input)="end.set(value($event))"></label>
            <button class="primary"><svg i="filter" [size]="17"></svg>Filtrer</button>
            <button type="button" class="lite" (click)="resetFilters()">Effacer</button>
          </form>
          @if (statsError()) { <p class="error" role="alert">{{ statsError() }}</p> }
          @if (stats(); as s) {
            <div class="metrics five">
              <div class="panel metric"><div class="row"><svg i="clock"></svg>En attente</div><b class="number">{{ s.pending }}</b></div>
              <div class="panel metric"><div class="row"><svg i="check"></svg>Acceptées</div><b class="number">{{ s.accepted }}</b></div>
              <div class="panel metric"><div class="row"><svg i="x"></svg>Refusées</div><b class="number">{{ s.rejected }}</b></div>
              <div class="panel metric"><div class="row"><svg i="bars"></svg>Total</div><b class="number">{{ s.total }}</b></div>
              <div class="panel metric"><div class="row"><svg i="clock"></svg>Délai moyen</div><b class="number">{{ delay(s.averageDecisionDelaySeconds) }}</b></div>
            </div>
            @if (s.total) {
              <div class="stack compact">
                <div class="between"><b>Répartition par canal</b>
                  <div class="line legend"><span>Web · {{ s.web ?? 0 }}</span><span>Telegram · {{ s.telegram ?? 0 }}</span></div>
                </div>
                <div class="track"><i [style.width.%]="(100 * (s.web ?? 0)) / s.total"></i><i style="flex:1"></i></div>
              </div>
            } @else {
              <app-empty icon="loan" title="Aucune demande sur cette période" text="Modifiez les dates de dépôt.">
                <button type="button" class="btn" (click)="resetFilters()">Effacer les filtres</button>
              </app-empty>
            }
          }
        </div>
      </section>

      <section class="panel">
        <div class="between head">
          <h2><div class="line">Opérations bancaires @if (live()) { <span class="badge live">En direct</span> } @else { <span class="badge neutral">Connexion…</span> }</div></h2>
          <span class="sub">Kafka Streams</span>
        </div>
        @if (accounts().length) {
          <div class="scroll">
            <table>
              <thead><tr><th>Compte</th><th>Client</th><th>Opérations</th><th>Crédits</th><th>Débits</th><th>Total crédité</th><th>Total débité</th><th>Devise</th></tr></thead>
              <tbody>
                @for (row of accounts(); track row.accountId) {
                  <tr [class.flash]="row.accountId === flashed()">
                    <td><a class="text" routerLink="/advisor/clients" [queryParams]="{ account: row.accountId }" [title]="row.accountId">{{ short(row.accountId) }}</a></td>
                    <td>{{ directory.customerName(row.customerId) }}</td>
                    <td>{{ row.operationsCount }}</td>
                    <td>{{ row.creditCount }}</td>
                    <td>{{ row.debitCount }}</td>
                    <td>{{ format(row.totalCredit) }}</td>
                    <td>{{ format(row.totalDebit) }}</td>
                    <td>{{ row.currency }}</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        } @else {
          <app-empty icon="bars" title="Aucune opération enregistrée" text="Enregistrez une opération dans Clients et comptes.">
            <a class="primary" routerLink="/advisor/clients"><svg i="users" [size]="17"></svg>Clients et comptes</a>
          </app-empty>
        }
      </section>

      <section class="panel">
        <div class="between head"><h2>Activité par minute</h2><span class="sub">Dernière heure</span></div>
        @if (windows().length) {
          <div class="byMinute">
            <div class="line legend"><span>Crédits</span><span>Débits</span></div>
            <div class="minuteGraph">
              @for (minute of minutes(); track $index) {
                <div class="tick" [title]="minute.time + ' · ' + (minute.credits + minute.debits) + ' opération(s)'">
                  <i [style.height.%]="(minute.credits / peak()) * 100"></i><i [style.height.%]="(minute.debits / peak()) * 100"></i>
                </div>
              }
            </div>
            <div class="between">@for (k of [0, 15, 30, 45, 59]; track k) { <small>{{ minutes()[k].time }}</small> }</div>
          </div>
          <div class="scroll">
            <table>
              <thead><tr><th>Heure</th><th>Compte</th><th>Opérations</th><th>Crédité</th><th>Débité</th></tr></thead>
              <tbody>
                @for (window of windows(); track window.windowStart + window.stats.accountId) {
                  <tr>
                    <td>{{ time(window.windowStart) }}</td>
                    <td>{{ short(window.stats.accountId) }}</td>
                    <td>{{ window.stats.operationsCount }}</td>
                    <td>{{ window.stats.totalCredit | money:window.stats.currency }}</td>
                    <td>{{ window.stats.totalDebit | money:window.stats.currency }}</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        } @else {
          <app-empty icon="clock" title="Aucune opération récente" text="Les opérations de la dernière heure apparaissent ici en temps réel." />
        }
      </section>
    </div>
  `
})
export class AdvisorDashboard implements OnInit, OnDestroy {
  private readonly analytics = inject(AnalyticsService);
  protected readonly directory = inject(Directory);
  private readonly subscriptions = new Subscription();
  private timer?: ReturnType<typeof setInterval>;

  protected readonly today = todayLabel();
  protected readonly start = signal('');
  protected readonly end = signal('');
  protected readonly stats = signal<CreditStats | null>(null);
  protected readonly statsError = signal('');
  protected readonly accounts = signal<AccountStats[]>([]);
  protected readonly windows = signal<WindowStats[]>([]);
  protected readonly live = signal(false);
  protected readonly flashed = signal<string | null>(null);

  protected readonly format = amount;
  protected readonly short = shortId;
  protected readonly time = clock;
  protected readonly delay = delayLabel;

  protected readonly minutes = computed<Minute[]>(() => {
    const base = Math.floor(Date.now() / 60000) * 60000;
    return Array.from({ length: 60 }, (_, i) => {
      const minute = new Date(base - (59 - i) * 60000);
      const inMinute = this.windows().filter(window => {
        const start = new Date(window.windowStart);
        return start.getHours() === minute.getHours() && start.getMinutes() === minute.getMinutes();
      });
      return {
        time: clock(minute),
        credits: inMinute.reduce((sum, window) => sum + window.stats.creditCount, 0),
        debits: inMinute.reduce((sum, window) => sum + window.stats.debitCount, 0)
      };
    });
  });
  protected readonly peak = computed(() => Math.max(3, ...this.minutes().map(minute => minute.credits + minute.debits)));

  ngOnInit() {
    this.directory.load();
    this.loadStats();
    this.analytics.accounts().subscribe({ next: list => { this.accounts.set(list); this.live.set(true); }, error: () => this.live.set(false) });
    this.loadWindows();
    this.timer = setInterval(() => this.loadWindows(), 15000);
    this.subscriptions.add(this.analytics.live(() => this.loadStats()).subscribe(update => {
      this.live.set(true);
      this.accounts.set([update, ...this.accounts().filter(row => row.accountId !== update.accountId)]);
      this.flashed.set(null);
      setTimeout(() => this.flashed.set(update.accountId));
      this.loadWindows();
    }));
  }

  ngOnDestroy() {
    this.subscriptions.unsubscribe();
    clearInterval(this.timer);
  }

  protected value(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected applyFilters(event: Event) {
    event.preventDefault();
    if (this.start() && this.end() && this.start() > this.end()) {
      this.statsError.set('La date de fin doit être postérieure ou égale à la date de début.');
      return;
    }
    this.loadStats();
  }

  protected resetFilters() {
    this.start.set('');
    this.end.set('');
    this.loadStats();
  }

  private loadStats() {
    this.analytics.creditStats(this.start(), this.end()).subscribe({
      next: stats => { this.stats.set(stats); this.statsError.set(''); },
      error: err => this.statsError.set(errorMessage(err))
    });
  }

  private loadWindows() {
    this.analytics.windows(new Date(Date.now() - 3600_000)).subscribe({
      next: list => this.windows.set([...list].sort((a, b) => b.windowStart.localeCompare(a.windowStart))),
      error: () => {}
    });
  }
}
