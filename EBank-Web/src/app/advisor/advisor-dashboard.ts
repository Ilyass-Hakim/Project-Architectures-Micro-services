import { Component, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe, SlicePipe } from '@angular/common';
import { Subscription, interval } from 'rxjs';
import { AnalyticsService } from '../core/analytics.service';
import { CreditService } from '../core/credit.service';
import { AccountStats, CreditStats, WindowStats } from '../core/models';
import { delayLabel, errorMessage } from '../core/format';

@Component({
  selector: 'app-advisor-dashboard',
  imports: [DatePipe, DecimalPipe, SlicePipe],
  template: `
    <section class="card">
      <div class="card-head">
        <h2>Demandes de crédit</h2>
        <div class="filters">
          <label>Déposées du <input type="date" [value]="from()" (change)="from.set($any($event.target).value); loadStats()"></label>
          <label>au <input type="date" [value]="to()" (change)="to.set($any($event.target).value); loadStats()"></label>
        </div>
      </div>
      @if (stats(); as s) {
        <div class="kpis">
          <div class="kpi"><span class="value">{{ s.pending }}</span><span class="name">En attente</span></div>
          <div class="kpi"><span class="value ok">{{ s.accepted }}</span><span class="name">Acceptées</span></div>
          <div class="kpi"><span class="value ko">{{ s.rejected }}</span><span class="name">Refusées</span></div>
          <div class="kpi"><span class="value">{{ delay(s.averageDecisionDelaySeconds) }}</span><span class="name">Délai moyen de décision</span></div>
        </div>
      }
      @if (statsError()) { <p class="error">{{ statsError() }}</p> }
    </section>

    <section class="card">
      <div class="card-head">
        <h2>Opérations bancaires en temps réel</h2>
        <span class="live" [class.on]="live()">{{ live() ? 'En direct' : 'Connexion…' }}</span>
      </div>
      @if (accounts().length === 0) {
        <p class="muted">Aucune opération enregistrée.</p>
      } @else {
        <table>
          <thead>
            <tr><th>Compte</th><th>Client</th><th class="num">Opérations</th><th class="num">Crédits</th>
              <th class="num">Débits</th><th class="num">Total crédité</th><th class="num">Total débité</th></tr>
          </thead>
          <tbody>
            @for (account of accounts(); track account.accountId) {
              <tr [class.flash]="account.accountId === lastUpdated()">
                <td class="mono">{{ account.accountId | slice:0:8 }}…</td>
                <td>#{{ account.customerId }}</td>
                <td class="num">{{ account.operationsCount }}</td>
                <td class="num">{{ account.creditCount }}</td>
                <td class="num">{{ account.debitCount }}</td>
                <td class="num">{{ account.totalCredit | number:'1.2-2' }} {{ account.currency }}</td>
                <td class="num">{{ account.totalDebit | number:'1.2-2' }} {{ account.currency }}</td>
              </tr>
            }
          </tbody>
        </table>
      }
    </section>

    <section class="card">
      <h2>Par minute (dernière heure)</h2>
      @if (windows().length === 0) {
        <p class="muted">Aucune opération sur la dernière heure.</p>
      } @else {
        <table>
          <thead>
            <tr><th>Période</th><th>Compte</th><th class="num">Opérations</th>
              <th class="num">Crédité</th><th class="num">Débité</th></tr>
          </thead>
          <tbody>
            @for (window of windows(); track window.windowStart + window.stats.accountId) {
              <tr>
                <td>{{ window.windowStart | date:'HH:mm' }} – {{ window.windowEnd | date:'HH:mm' }}</td>
                <td class="mono">{{ window.stats.accountId | slice:0:8 }}…</td>
                <td class="num">{{ window.stats.operationsCount }}</td>
                <td class="num">{{ window.stats.totalCredit | number:'1.2-2' }}</td>
                <td class="num">{{ window.stats.totalDebit | number:'1.2-2' }}</td>
              </tr>
            }
          </tbody>
        </table>
      }
    </section>
  `
})
export class AdvisorDashboard implements OnInit, OnDestroy {
  private readonly credits = inject(CreditService);
  private readonly analytics = inject(AnalyticsService);
  private readonly subscriptions = new Subscription();

  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly stats = signal<CreditStats | null>(null);
  protected readonly statsError = signal('');
  protected readonly accounts = signal<AccountStats[]>([]);
  protected readonly windows = signal<WindowStats[]>([]);
  protected readonly live = signal(false);
  protected readonly lastUpdated = signal<string | null>(null);
  protected readonly delay = delayLabel;

  ngOnInit() {
    this.loadStats();
    this.loadOperations();
    this.subscriptions.add(interval(10000).subscribe(() => this.loadStats()));
    this.subscriptions.add(this.analytics.live().subscribe(update => {
      this.live.set(true);
      this.lastUpdated.set(update.accountId);
      const others = this.accounts().filter(account => account.accountId !== update.accountId);
      this.accounts.set([update, ...others]);
      this.loadWindows();
    }));
  }

  ngOnDestroy() {
    this.subscriptions.unsubscribe();
  }

  protected loadStats() {
    this.credits.stats(this.from(), this.to()).subscribe({
      next: stats => {
        this.stats.set(stats);
        this.statsError.set('');
      },
      error: err => this.statsError.set(errorMessage(err))
    });
  }

  private loadOperations() {
    this.analytics.accounts().subscribe({
      next: list => {
        this.accounts.set(list);
        this.live.set(true);
      },
      error: () => this.live.set(false)
    });
    this.loadWindows();
  }

  private loadWindows() {
    this.analytics.windows(new Date(Date.now() - 3600_000)).subscribe(list => this.windows.set(list));
  }
}
