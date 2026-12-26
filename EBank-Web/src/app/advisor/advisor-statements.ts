import { Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Directory } from '../core/directory';
import { errorMessage, monthKey, monthLabel, shortId } from '../core/format';
import { Statement } from '../core/models';
import { MoneyPipe } from '../core/money.pipe';
import { StatementService } from '../core/statement.service';
import { EmptyState } from '../shared/empty-state';
import { Icon } from '../shared/icon';
import { PageTitle } from '../shared/page-title';
import { StatementDoc } from '../shared/statement-doc';

@Component({
  selector: 'app-advisor-statements',
  imports: [RouterLink, MoneyPipe, EmptyState, Icon, PageTitle, StatementDoc],
  template: `
    <app-page-title heading="Relevés" sub="Générez et consultez les documents de vos clients." />
    @if (viewed(); as s) {
      <div class="stack">
        <div class="line"><a class="btn" routerLink="/advisor/statements"><svg i="list" [size]="17"></svg>Tous les relevés</a></div>
        <app-statement-doc [statement]="s" [holder]="directory.customerName(s.customerId)" [email]="directory.customer(s.customerId)?.email ?? ''"
                           [accountType]="directory.account(s.accountId)?.type" />
      </div>
    } @else {
      <div class="stack">
        <section class="panel">
          <div class="between head"><h2>Génération des relevés</h2></div>
          <div class="stack">
            <form class="fields" (submit)="generate($event)">
              <label>Mois écoulé<input name="m" type="month" [max]="lastMonth" required [value]="period()" (input)="period.set($any($event.target).value)"></label>
              <button class="primary" [disabled]="running()"><svg i="file" [size]="17"></svg>{{ running() ? 'Génération…' : 'Générer' }}</button>
            </form>
            @if (result()) { <div class="success" role="status">{{ result() }}</div> }
            @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
            <p class="sub">Les relevés sont édités automatiquement le 1er de chaque mois pour le mois écoulé (Spring Batch).</p>
          </div>
        </section>
        <section class="panel">
          <div class="between head">
            <h2>Tous les relevés</h2>
            <label><select aria-label="Filtrer par mois" [value]="monthFilter()" (change)="monthFilter.set($any($event.target).value)">
              <option value="">Tous les mois</option>
              @for (m of months(); track m) { <option [value]="m">{{ month(m) }}</option> }
            </select></label>
          </div>
          @if (!loaded()) {
            <app-empty [loading]="true" title="Chargement en cours…" />
          } @else if (shown().length) {
            <div class="scroll">
              <table>
                <thead><tr><th>Période</th><th>Compte</th><th>Client</th><th>Ouverture</th><th>Crédits</th><th>Débits</th><th>Clôture</th><th>Opérations</th></tr></thead>
                <tbody>
                  @for (s of shown(); track s.id) {
                    <tr>
                      <td>{{ month(s.period) }}</td>
                      <td><a class="text" routerLink="/advisor/statements" [queryParams]="{ id: s.id }">{{ short(s.accountId) }}</a></td>
                      <td>{{ directory.customerName(s.customerId) }}</td>
                      <td>{{ s.openingBalance | money:s.currency:false:true }}</td>
                      <td>{{ s.totalCredit | money:s.currency:false:true }}</td>
                      <td>{{ s.totalDebit | money:s.currency:false:true }}</td>
                      <td>{{ s.closingBalance | money:s.currency:false:true }}</td>
                      <td>{{ s.operationsCount }}</td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          } @else {
            <app-empty title="Aucun relevé pour le moment" text="Générez les relevés d’un mois écoulé." />
          }
        </section>
      </div>
    }
  `
})
export class AdvisorStatements implements OnInit {
  readonly id = input<string>();

  protected readonly directory = inject(Directory);
  private readonly statementsApi = inject(StatementService);

  protected readonly lastMonth = monthKey(-1);
  protected readonly statements = signal<Statement[]>([]);
  protected readonly loaded = signal(false);
  protected readonly period = signal(monthKey(-1));
  protected readonly monthFilter = signal('');
  protected readonly running = signal(false);
  protected readonly result = signal('');
  protected readonly error = signal('');
  protected readonly month = monthLabel;
  protected readonly short = shortId;

  protected readonly months = computed(() => [...new Set(this.statements().map(statement => statement.period))]);
  protected readonly shown = computed(() => this.statements().filter(statement => !this.monthFilter() || statement.period === this.monthFilter()));
  protected readonly viewed = computed(() => this.statements().find(statement => statement.id === Number(this.id())) ?? null);

  ngOnInit() {
    this.directory.load();
    this.load();
  }

  protected generate(event: Event) {
    event.preventDefault();
    const period = this.period();
    if (!/^20\d\d-(0[1-9]|1[0-2])$/.test(period) || period > this.lastMonth) {
      this.error.set('Choisissez un mois écoulé.');
      return;
    }
    this.running.set(true);
    this.error.set('');
    this.result.set('');
    this.statementsApi.generate(period).subscribe({
      next: result => {
        this.running.set(false);
        this.result.set(`${monthLabel(result.period)} · Génération terminée · ${result.statements} relevé(s) produit(s)`);
        this.monthFilter.set(result.period);
        this.load();
      },
      error: err => {
        this.running.set(false);
        this.error.set(errorMessage(err, 'La génération a échoué. Réessayez dans quelques instants.'));
      }
    });
  }

  private load() {
    this.statementsApi.all().subscribe({
      next: list => { this.statements.set(list); this.loaded.set(true); },
      error: () => this.loaded.set(true)
    });
  }
}
