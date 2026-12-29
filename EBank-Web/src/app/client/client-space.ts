import { Component, OnInit, computed, inject, signal, viewChild } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { ClientSession } from '../core/client-session';
import { CreditService } from '../core/credit.service';
import {
  accountTypeLabel, amount, clock, longDate, monthKey, monthLabel, operationLabel, shortDate, shortId, signed, statusClass, statusLabel, todayLabel
} from '../core/format';
import { CreditRequest, Operation, Statement } from '../core/models';
import { MoneyPipe } from '../core/money.pipe';
import { Prefs } from '../core/prefs';
import { StatementService } from '../core/statement.service';
import { ActivityChart } from '../shared/activity-chart';
import { BalanceChart } from '../shared/balance-chart';
import { EmptyState } from '../shared/empty-state';
import { Icon } from '../shared/icon';
import { Menu } from '../shared/menu';
import { Modal } from '../shared/modal';
import { PageTitle } from '../shared/page-title';

@Component({
  selector: 'app-client-space',
  imports: [RouterLink, MoneyPipe, ActivityChart, BalanceChart, EmptyState, Icon, Menu, Modal, PageTitle],
  template: `
    <app-page-title [heading]="'Bonjour ' + firstName()" [sub]="today">
      <a class="btn" routerLink="/client/transfers"><svg i="transfer" [size]="18"></svg>Faire un virement</a>
    </app-page-title>

    @if (session.error()) { <p class="error" role="alert">{{ session.error() }}</p><br> }

    @if (!session.ready()) {
      <section class="panel"><app-empty [loading]="true" title="Chargement en cours…" /></section>
    } @else if (!session.accounts().length) {
      <section class="panel"><app-empty icon="wallet" title="Aucun compte rattaché" text="Contactez votre conseiller pour retrouver vos comptes." /></section>
    } @else {
      <div class="stack overview">
        <section class="panel hero">
          <img class="bankArt" src="/assets/bank-art.webp" alt="" aria-hidden="true">
          <div>
            <div class="row eyeline">Solde total
              <button type="button" class="eye" [attr.aria-label]="prefs.hidden() ? 'Afficher les montants' : 'Masquer les montants'" (click)="prefs.toggleHidden()">
                <svg [i]="prefs.hidden() ? 'hidden' : 'eye'" [size]="17"></svg>
              </button>
            </div>
            <div class="amount">{{ prefs.hidden() ? '••••••' : format(total()) }} <span>{{ currency() }}</span></div>
          </div>
          <div class="flows">
            <div class="row"><span class="icon"><svg i="down" [size]="20"></svg></span>
              <div><small>Entrées du mois</small><b>{{ flows().credit | money:currency() }}</b></div></div>
            <div class="row"><span class="icon out"><svg i="up" [size]="20"></svg></span>
              <div><small>Sorties du mois</small><b>{{ flows().debit | money:currency() }}</b></div></div>
          </div>
        </section>

        <div class="grid primegrid">
          <app-balance-chart [operations]="session.operations()" [balance]="total()" />
          <section class="panel accts">
            <div class="between head"><h2><span class="row">Mes comptes <span class="count">{{ session.accounts().length }}</span></span></h2></div>
            @for (account of session.accounts(); track account.id) {
              <a class="accountRow" [routerLink]="['/client/accounts', account.id]">
                <span class="accTop">
                  <span class="icon" [class.violet]="account.type === 'SAVING_ACCOUNT'"><svg [i]="account.type === 'SAVING_ACCOUNT' ? 'pig' : 'bank'" [size]="23"></svg></span>
                  <span><b>{{ typeLabel(account.type) }}</b><small>{{ short(account.id) }}</small></span>
                  <span class="accNext"><svg i="next" [size]="17"></svg></span>
                </span>
                <span class="accBtm"><strong>{{ account.balance | money:account.currency }}</strong><small>Ouvert le {{ date(account.createdAt) }}</small></span>
              </a>
            }
          </section>
        </div>

        <div class="grid lower">
          <section class="panel history">
            <div class="between head">
              <h2>Derniers mouvements</h2>
              <app-menu buttonClass="btn slim">
                <ng-container ngProjectAs="[label]"><svg i="filter" [size]="16"></svg>{{ filterLabel() }}</ng-container>
                <button type="button" class="option" [class.active]="!accountFilter()" (click)="accountFilter.set('')">Tous les comptes</button>
                @for (account of session.accounts(); track account.id) {
                  <button type="button" class="option" [class.active]="accountFilter() === account.id" (click)="accountFilter.set(account.id)">
                    {{ typeLabel(account.type) }} {{ short(account.id) }}</button>
                }
              </app-menu>
            </div>
            @for (operation of recent(); track operation.id) {
              <button type="button" class="movement" (click)="inspect(operation)">
                <span class="row">
                  <span class="icon" [class.rose]="operation.type === 'DEBIT'"><svg [i]="operation.type === 'CREDIT' ? 'down' : 'up'" [size]="20"></svg></span>
                  <span style="min-width:0;overflow-wrap:anywhere"><strong>{{ label(operation) }}</strong>
                    <small>{{ date(operation.operationDate) }}<span class="mobile"> · {{ short(operation.accountId) }}</span></small></span>
                </span>
                <span class="sub">{{ typeOf(operation.accountId) }}<small>{{ short(operation.accountId) }}</small></span>
                <span class="money" [class.pos]="operation.type === 'CREDIT'" [class.neg]="operation.type === 'DEBIT'">
                  <svg [i]="operation.type === 'CREDIT' ? 'down' : 'up'" [size]="16"></svg>{{ value(operation) | money:currencyOf(operation.accountId):true }}
                </span>
              </button>
            } @empty {
              <app-empty title="Aucun mouvement" text="Aucune opération n’a encore été enregistrée sur ce compte." />
            }
          </section>

          <div class="stack">
            <a routerLink="/client/credits" class="panel service">
              <div class="between"><div class="row"><span class="icon indigo"><svg i="loan" [size]="20"></svg></span><h2>Mes crédits</h2></div><svg i="next" [size]="18"></svg></div>
              <div class="loanCounts">
                <div><b>{{ count('PENDING') }}</b><span>En attente</span></div>
                <div><b>{{ count('ACCEPTED') }}</b><span>Acceptée{{ count('ACCEPTED') > 1 ? 's' : '' }}</span></div>
                <div><b>{{ count('REJECTED') }}</b><span>Refusée{{ count('REJECTED') > 1 ? 's' : '' }}</span></div>
              </div>
              @if (requests()[0]; as last) {
                <div class="recent"><small>Dernière demande</small>
                  <div class="between"><b>{{ last.amount | money }} · {{ last.durationMonths }} mois</b><span class="badge {{ cls(last.status) }}">{{ status(last.status) }}</span></div>
                </div>
              } @else {
                <div class="recent"><small>Aucune demande</small><div class="between"><b>Déposer une demande</b><svg i="plus" [size]="19"></svg></div></div>
              }
            </a>
            <a routerLink="/client/statements" class="panel service">
              <div class="between"><div class="row"><span class="icon violet"><svg i="file" [size]="20"></svg></span><h2>Relevés</h2></div><svg i="next" [size]="18"></svg></div>
              <div class="recent"><small>Dernier relevé disponible</small>
                <div class="between"><b>{{ statements()[0] ? month(statements()[0].period) : 'Aucun pour le moment' }}</b><svg i="calendar" [size]="19"></svg></div>
              </div>
            </a>
            <a routerLink="/client/telegram" class="panel service">
              <div class="between"><div class="row"><span class="icon blue"><svg i="send" [size]="20"></svg></span><h2>Assistant Telegram</h2></div><svg i="next" [size]="18"></svg></div>
              @if (session.telegram()?.linked) {
                <div class="line"><span class="badge live">Lié</span><span class="sub">Depuis le {{ full(session.telegram()!.linkedAt!) }}</span></div>
              } @else {
                <span class="badge neutral">Non lié</span>
              }
            </a>
          </div>
        </div>

        <app-activity-chart [operations]="session.operations()" />
      </div>
    }

    <app-modal #detail title="Détail du mouvement">
      @if (selected(); as op) {
        <div class="stack">
          <div class="row">
            <span class="icon" [class.rose]="op.type === 'DEBIT'"><svg [i]="op.type === 'CREDIT' ? 'down' : 'up'" [size]="22"></svg></span>
            <div><h2 style="overflow-wrap:anywhere">{{ label(op) }}</h2><small>{{ full(op.operationDate) }} à {{ time(op.operationDate) }}</small></div>
          </div>
          <div class="between">
            <span class="row" [class.pos]="op.type === 'CREDIT'" [class.neg]="op.type === 'DEBIT'"><svg [i]="op.type === 'CREDIT' ? 'down' : 'up'" [size]="16"></svg>{{ op.type === 'CREDIT' ? 'Crédit' : 'Débit' }}</span>
            <span class="money" [class.pos]="op.type === 'CREDIT'" [class.neg]="op.type === 'DEBIT'">{{ value(op) | money:currencyOf(op.accountId):true }}</span>
          </div>
          <hr>
          <div class="between"><span class="sub">Compte</span><b>{{ typeOf(op.accountId) }} · {{ short(op.accountId) }}</b></div>
          <div class="between"><span class="sub">Solde après l’opération</span><b>{{ op.balanceAfter | money:currencyOf(op.accountId) }}</b></div>
          <button type="button" class="primary" (click)="openAccount(op.accountId)"><svg i="wallet" [size]="17"></svg>Consulter le compte</button>
        </div>
      }
    </app-modal>
  `
})
export class ClientSpace implements OnInit {
  protected readonly session = inject(ClientSession);
  protected readonly prefs = inject(Prefs);
  private readonly credits = inject(CreditService);
  private readonly statementsApi = inject(StatementService);
  private readonly router = inject(Router);
  private readonly detail = viewChild.required<Modal>('detail');

  protected readonly today = todayLabel();
  protected readonly requests = signal<CreditRequest[]>([]);
  protected readonly statements = signal<Statement[]>([]);
  protected readonly accountFilter = signal('');
  protected readonly selected = signal<Operation | null>(null);

  protected readonly format = amount;
  protected readonly typeLabel = accountTypeLabel;
  protected readonly short = shortId;
  protected readonly label = operationLabel;
  protected readonly value = signed;
  protected readonly status = statusLabel;
  protected readonly cls = statusClass;
  protected readonly month = monthLabel;
  protected readonly full = longDate;
  protected readonly time = clock;
  protected readonly date = (value: string) => shortDate(value);

  protected readonly firstName = computed(() => (this.session.customer()?.name ?? '').split(' ')[0]);
  protected readonly currency = computed(() => this.session.accounts()[0]?.currency ?? 'MAD');
  protected readonly total = computed(() => this.session.accounts().reduce((sum, account) => sum + account.balance, 0));
  protected readonly flows = computed(() => {
    const month = monthKey(0);
    const ops = this.session.operations().filter(op => op.operationDate.startsWith(month));
    return {
      credit: ops.filter(op => op.type === 'CREDIT').reduce((sum, op) => sum + op.amount, 0),
      debit: ops.filter(op => op.type === 'DEBIT').reduce((sum, op) => sum + op.amount, 0)
    };
  });
  protected readonly recent = computed(() =>
    this.session.operations().filter(op => !this.accountFilter() || op.accountId === this.accountFilter()).slice(0, 8));
  protected readonly filterLabel = computed(() => {
    const account = this.session.account(this.accountFilter());
    return account ? accountTypeLabel(account.type) : 'Tous les comptes';
  });

  ngOnInit() {
    this.session.refresh();
    this.credits.mine().subscribe({
      next: list => this.requests.set([...list].sort((a, b) => b.submittedAt.localeCompare(a.submittedAt))),
      error: () => this.requests.set([])
    });
    this.statementsApi.mine().subscribe({ next: list => this.statements.set(list), error: () => this.statements.set([]) });
  }

  protected count(status: CreditRequest['status']): number {
    return this.requests().filter(request => request.status === status).length;
  }

  protected typeOf(accountId: string): string {
    return accountTypeLabel(this.session.account(accountId)?.type);
  }

  protected currencyOf(accountId: string): string {
    return this.session.account(accountId)?.currency ?? 'MAD';
  }

  protected inspect(operation: Operation) {
    this.selected.set(operation);
    this.detail().show();
  }

  protected openAccount(accountId: string) {
    this.detail().close();
    this.router.navigate(['/client/accounts', accountId]);
  }
}
