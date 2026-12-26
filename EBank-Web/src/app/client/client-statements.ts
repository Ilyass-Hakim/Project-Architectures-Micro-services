import { Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ClientSession } from '../core/client-session';
import { accountTypeLabel, monthLabel, shortId } from '../core/format';
import { Statement } from '../core/models';
import { MoneyPipe } from '../core/money.pipe';
import { StatementService } from '../core/statement.service';
import { EmptyState } from '../shared/empty-state';
import { PageTitle } from '../shared/page-title';
import { StatementDoc } from '../shared/statement-doc';

@Component({
  selector: 'app-client-statements',
  imports: [RouterLink, MoneyPipe, EmptyState, PageTitle, StatementDoc],
  template: `
    <app-page-title heading="Relevés de compte" sub="Retrouvez vos documents mensuels." />
    <div class="stack">
      <div class="note">Les relevés sont édités automatiquement le 1er de chaque mois pour le mois écoulé.</div>
      @if (!loaded()) {
        <section class="panel"><app-empty [loading]="true" title="Chargement en cours…" /></section>
      } @else if (error()) {
        <section class="panel"><app-empty icon="alert" title="Service indisponible" text="Impossible de charger vos relevés pour le moment." /></section>
      } @else if (!statements().length) {
        <section class="panel"><app-empty title="Aucun relevé pour le moment" text="Revenez le 1er du mois prochain pour consulter votre relevé." /></section>
      } @else {
        <div class="grid side">
          <aside class="panel stack compact" style="max-height:min(55vh,590px);overflow:auto">
            @for (group of periods(); track group.period) {
              <h3>{{ month(group.period) }}</h3>
              @for (statement of group.items; track statement.id) {
                <a routerLink="/client/statements" [queryParams]="{ id: statement.id }" class="choice" [class.active]="selected()?.id === statement.id">
                  <b>{{ typeOf(statement.accountId) }}</b><small>{{ short(statement.accountId) }}</small>
                  <div class="between" style="margin-top:6px"><small>Clôture</small><b>{{ statement.closingBalance | money:statement.currency }}</b></div>
                </a>
              }
            }
          </aside>
          @if (selected(); as s) {
            <app-statement-doc [statement]="s" [holder]="session.customer()?.name ?? ''" [email]="session.customer()?.email ?? ''"
                               [accountType]="session.account(s.accountId)?.type" />
          }
        </div>
      }
    </div>
  `
})
export class ClientStatements implements OnInit {
  readonly id = input<string>();

  protected readonly session = inject(ClientSession);
  private readonly statementsApi = inject(StatementService);

  protected readonly statements = signal<Statement[]>([]);
  protected readonly loaded = signal(false);
  protected readonly error = signal(false);
  protected readonly month = monthLabel;
  protected readonly short = shortId;

  protected readonly periods = computed(() => {
    const groups = new Map<string, Statement[]>();
    for (const statement of this.statements()) groups.set(statement.period, [...(groups.get(statement.period) ?? []), statement]);
    return [...groups].map(([period, items]) => ({ period, items }));
  });

  protected readonly selected = computed<Statement | null>(() =>
    this.statements().find(statement => statement.id === Number(this.id())) ?? this.statements()[0] ?? null);

  ngOnInit() {
    this.session.load();
    this.statementsApi.mine().subscribe({
      next: list => { this.statements.set(list); this.loaded.set(true); },
      error: () => { this.error.set(true); this.loaded.set(true); }
    });
  }

  protected typeOf(accountId: string): string {
    return accountTypeLabel(this.session.account(accountId)?.type);
  }
}
