import { Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ClientSession } from '../core/client-session';
import { accountTypeLabel, amount, clock, longDate, monthLabel, operationLabel, shortDate, signed } from '../core/format';
import { Statement } from '../core/models';
import { MoneyPipe } from '../core/money.pipe';
import { Prefs } from '../core/prefs';
import { StatementService } from '../core/statement.service';
import { BalanceChart } from '../shared/balance-chart';
import { EmptyState } from '../shared/empty-state';
import { Icon } from '../shared/icon';
import { PageTitle } from '../shared/page-title';

@Component({
  selector: 'app-account-detail',
  imports: [RouterLink, MoneyPipe, BalanceChart, EmptyState, Icon, PageTitle],
  template: `
    <app-page-title heading="Mes comptes" sub="Consultez le solde et les mouvements de chaque compte." />

    @if (!session.ready()) {
      <section class="panel"><app-empty [loading]="true" title="Chargement en cours…" /></section>
    } @else if (!account()) {
      <div class="panel">
        <app-empty icon="alert" title="Compte non rattaché à votre profil" text="Sélectionnez un compte associé à votre espace.">
          <a class="primary" routerLink="/client"><svg i="wallet" [size]="17"></svg>Vue d’ensemble</a>
        </app-empty>
      </div>
    } @else {
      @let a = account()!;
      <div class="stack">
        <div class="line">
          <div class="tabs">
            @for (other of session.accounts(); track other.id) {
              <a [routerLink]="['/client/accounts', other.id]" [class.active]="other.id === a.id" [attr.aria-current]="other.id === a.id ? 'page' : null">
                <svg [i]="other.type === 'SAVING_ACCOUNT' ? 'pig' : 'bank'" [size]="17"></svg>{{ typeLabel(other.type) }}</a>
            }
          </div>
        </div>
        <div class="split">
          <section class="panel hero">
            <img class="bankArt" src="/assets/bank-art.webp" alt="" aria-hidden="true">
            <div>
              <div class="row eyeline">Solde disponible
                <button type="button" class="eye" [attr.aria-label]="prefs.hidden() ? 'Afficher les montants' : 'Masquer les montants'" (click)="prefs.toggleHidden()">
                  <svg [i]="prefs.hidden() ? 'hidden' : 'eye'" [size]="17"></svg>
                </button>
              </div>
              <div class="amount">{{ prefs.hidden() ? '••••••' : format(a.balance) }} <span>{{ a.currency }}</span></div>
              <div class="copy">Ouvert le {{ full(a.createdAt) }} · {{ a.currency }}</div>
            </div>
            <div><h2>{{ typeLabel(a.type) }}</h2><div class="copy">{{ a.id }}</div></div>
          </section>
          <app-balance-chart [operations]="operations()" [balance]="a.balance" [extrema]="true" />
        </div>
        <div class="metrics">
          <div class="panel metric"><div class="row"><svg i="down"></svg>Total des entrées</div><b class="number">{{ totals().credit | money:a.currency }}</b></div>
          <div class="panel metric"><div class="row"><svg i="up"></svg>Total des sorties</div><b class="number">{{ totals().debit | money:a.currency }}</b></div>
          <div class="panel metric"><div class="row"><svg i="list"></svg>Mouvements</div><b class="number">{{ operations().length }}</b></div>
        </div>
        <section class="panel">
          <div class="between head">
            <h2>Mouvements</h2>
            <div class="tabs">
              @for (option of filters; track option.value) {
                <button type="button" [class.active]="filter() === option.value" [attr.aria-pressed]="filter() === option.value" (click)="filter.set(option.value)">{{ option.label }}</button>
              }
            </div>
          </div>
          @if (shown().length) {
            <div style="max-height:490px" class="scroll">
              <table>
                <thead><tr><th>Date et heure</th><th>Libellé</th><th>Type</th><th>Montant</th><th>Solde après</th></tr></thead>
                <tbody>
                  @for (op of shown(); track op.id) {
                    <tr>
                      <td>{{ date(op.operationDate) }} · {{ time(op.operationDate) }}</td>
                      <td><b>{{ label(op) }}</b></td>
                      <td><span class="row" [class.pos]="op.type === 'CREDIT'" [class.neg]="op.type === 'DEBIT'"><svg [i]="op.type === 'CREDIT' ? 'down' : 'up'" [size]="16"></svg>{{ op.type === 'CREDIT' ? 'Crédit' : 'Débit' }}</span></td>
                      <td><span class="money" [class.pos]="op.type === 'CREDIT'" [class.neg]="op.type === 'DEBIT'">{{ value(op) | money:a.currency:true }}</span></td>
                      <td>{{ op.balanceAfter | money:a.currency }}</td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          } @else {
            <app-empty title="Aucun mouvement" text="Modifiez le filtre pour voir les autres opérations." />
          }
        </section>
        <section class="panel">
          <div class="between head"><h2>Relevés du compte</h2></div>
          @for (statement of statements(); track statement.id) {
            <a class="navitem" routerLink="/client/statements" [queryParams]="{ id: statement.id }">
              <span class="icon"><svg i="file" [size]="18"></svg></span>
              <div><b>{{ month(statement.period) }}</b><small>Solde de clôture</small></div>
              <span class="money" style="margin-left:auto">{{ statement.closingBalance | money:statement.currency }}</span>
              <svg i="next" [size]="16"></svg>
            </a>
          } @empty {
            <app-empty title="Aucun relevé pour le moment" text="Revenez le 1er du mois prochain." />
          }
        </section>
      </div>
    }
  `
})
export class AccountDetail implements OnInit {
  readonly id = input<string>();

  protected readonly session = inject(ClientSession);
  protected readonly prefs = inject(Prefs);
  private readonly statementsApi = inject(StatementService);

  private readonly allStatements = signal<Statement[]>([]);
  protected readonly filter = signal<'' | 'CREDIT' | 'DEBIT'>('');
  protected readonly filters = [{ value: '' as const, label: 'Tous' }, { value: 'CREDIT' as const, label: 'Crédits' }, { value: 'DEBIT' as const, label: 'Débits' }];

  protected readonly format = amount;
  protected readonly typeLabel = accountTypeLabel;
  protected readonly label = operationLabel;
  protected readonly value = signed;
  protected readonly month = monthLabel;
  protected readonly full = longDate;
  protected readonly time = clock;
  protected readonly date = (value: string) => shortDate(value);

  protected readonly account = computed(() => {
    const accounts = this.session.accounts();
    const id = this.id();
    return id ? accounts.find(account => account.id === id) : accounts[0];
  });
  protected readonly operations = computed(() => this.session.operations().filter(op => op.accountId === this.account()?.id));
  protected readonly shown = computed(() => this.filter() ? this.operations().filter(op => op.type === this.filter()) : this.operations());
  protected readonly totals = computed(() => ({
    credit: this.operations().filter(op => op.type === 'CREDIT').reduce((sum, op) => sum + op.amount, 0),
    debit: this.operations().filter(op => op.type === 'DEBIT').reduce((sum, op) => sum + op.amount, 0)
  }));
  protected readonly statements = computed(() => this.allStatements().filter(statement => statement.accountId === this.account()?.id));

  ngOnInit() {
    this.session.refresh();
    this.statementsApi.mine().subscribe({ next: list => this.allStatements.set(list), error: () => this.allStatements.set([]) });
  }
}
