import { Component, OnInit, computed, effect, inject, input, signal, untracked, viewChild } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { BankService } from '../core/bank.service';
import { Directory } from '../core/directory';
import { accountTypeLabel, clock, errorMessage, operationLabel, shortDate, shortId, signed } from '../core/format';
import { Operation, OperationType } from '../core/models';
import { MoneyPipe } from '../core/money.pipe';
import { EmptyState } from '../shared/empty-state';
import { Icon } from '../shared/icon';
import { Modal } from '../shared/modal';
import { PageTitle } from '../shared/page-title';

@Component({
  selector: 'app-advisor-clients',
  imports: [RouterLink, MoneyPipe, EmptyState, Icon, Modal, PageTitle],
  template: `
    <app-page-title heading="Clients et comptes" sub="Sélectionnez un client puis un compte pour consulter ses opérations." />
    @if (!loaded()) {
      <section class="panel"><app-empty [loading]="true" title="Chargement en cours…" /></section>
    } @else if (!directory.customers().length) {
      <section class="panel"><app-empty icon="users" title="Aucun client" text="Actualisez pour récupérer la liste des clients.">
        <button type="button" class="primary" (click)="reload()"><svg i="refresh" [size]="17"></svg>Actualiser</button>
      </app-empty></section>
    } @else {
      <div class="stack">
        <div class="grid side">
          <section class="panel">
            <div class="between head"><h2>Clients</h2></div>
            <div class="stack compact">
              @for (customer of directory.customers(); track customer.id) {
                <a class="choice" routerLink="/advisor/clients" [queryParams]="{ customer: customer.id }" [class.active]="customer.id === customerId()">
                  <b>{{ customer.name }}</b><small class="ids">{{ customer.email }}</small>
                </a>
              }
            </div>
          </section>
          <div class="stack">
            <section class="panel">
              <div class="between head"><h2>{{ selectedCustomer()?.name }}</h2></div>
              <div class="sub">{{ selectedCustomer()?.email }} · Client n° {{ customerId() }}</div>
              @for (account of customerAccounts(); track account.id) {
                <a class="account" routerLink="/advisor/clients" [queryParams]="{ account: account.id }">
                  <span class="icon" [class.purple]="account.type === 'SAVING_ACCOUNT'"><svg [i]="account.type === 'SAVING_ACCOUNT' ? 'pig' : 'bank'" [size]="24"></svg></span>
                  <div><strong>{{ typeLabel(account.type) }}</strong><small class="id">{{ short(account.id) }}</small></div>
                  <div class="balance">{{ account.balance | money:account.currency }}<small>Ouvert le {{ date(account.createdAt) }}</small></div>
                  <svg i="next" [size]="18"></svg>
                </a>
              } @empty {
                <app-empty icon="wallet" title="Aucun compte" text="Ce client n’a pas encore de compte." />
              }
            </section>
            @if (selectedAccount(); as a) {
              <div class="panel stack compact">
                <div class="between"><h2>Compte sélectionné</h2><b>{{ short(a.id) }}</b></div>
                <span class="ids">{{ typeLabel(a.type) }} · {{ a.id }}</span>
                <div class="between"><span class="sub">Solde disponible</span><h2>{{ a.balance | money:a.currency:false:true }}</h2></div>
              </div>
            }
          </div>
        </div>

        @if (selectedAccount(); as a) {
          <section class="panel">
            <div class="between head">
              <h2>Mouvements</h2>
              <button type="button" class="primary" (click)="openOperation()"><svg i="plus" [size]="17"></svg>Enregistrer une opération</button>
            </div>
            @if (operations().length) {
              <div style="max-height:490px" class="scroll">
                <table>
                  <thead><tr><th>Date et heure</th><th>Libellé</th><th>Type</th><th>Montant</th><th>Solde après</th></tr></thead>
                  <tbody>
                    @for (op of operations(); track op.id) {
                      <tr>
                        <td>{{ date(op.operationDate) }} · {{ time(op.operationDate) }}</td>
                        <td><b>{{ label(op) }}</b></td>
                        <td><span class="row" [class.pos]="op.type === 'CREDIT'" [class.neg]="op.type === 'DEBIT'"><svg [i]="op.type === 'CREDIT' ? 'down' : 'up'" [size]="16"></svg>{{ op.type === 'CREDIT' ? 'Crédit' : 'Débit' }}</span></td>
                        <td><span class="money" [class.pos]="op.type === 'CREDIT'" [class.neg]="op.type === 'DEBIT'">{{ value(op) | money:a.currency:true:true }}</span></td>
                        <td>{{ op.balanceAfter | money:a.currency:false:true }}</td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
            } @else {
              <app-empty title="Aucun mouvement" text="Enregistrez la première opération de ce compte." />
            }
          </section>
        }
      </div>
    }

    <app-modal #operation title="Enregistrer une opération">
      @if (selectedAccount(); as a) {
        <form class="stack" (submit)="saveOperation($event)">
          <div class="note">{{ selectedCustomer()?.name }} · {{ short(a.id) }}<br><b>{{ a.balance | money:a.currency:false:true }}</b></div>
          <label>Type
            <select name="type" [value]="opType()" (change)="opType.set($any($event.target).value)">
              <option value="CREDIT">Crédit</option><option value="DEBIT">Débit</option>
            </select>
          </label>
          <label>Montant en {{ a.currency }}
            <input type="number" step="0.01" min="0.01" name="amount" placeholder="0,00" required [value]="opAmount()" (input)="opAmount.set($any($event.target).value)">
          </label>
          <label>Libellé
            <input name="label" required maxlength="65" placeholder="Ex. Salaire" [value]="opLabel()" (input)="opLabel.set($any($event.target).value)">
          </label>
          @if (opError()) { <p class="error" role="alert">{{ opError() }}</p> }
          <div class="line">
            <button class="primary" [disabled]="saving()">Enregistrer</button>
            <button type="button" class="btn" (click)="operationModal().close()">Annuler</button>
          </div>
        </form>
      }
    </app-modal>

    <app-modal #saved title="Opération enregistrée">
      <div class="stack">
        <p class="success">{{ savedText() }}</p>
        <div class="line">
          <button type="button" class="primary" (click)="toDashboard()"><svg i="home" [size]="17"></svg>Tableau de bord</button>
          <button type="button" class="btn" (click)="savedModal().close()">Fermer</button>
        </div>
      </div>
    </app-modal>
  `
})
export class AdvisorClients implements OnInit {
  readonly customer = input<string>();
  readonly account = input<string>();

  protected readonly directory = inject(Directory);
  private readonly bank = inject(BankService);
  private readonly router = inject(Router);
  protected readonly operationModal = viewChild.required<Modal>('operation');
  protected readonly savedModal = viewChild.required<Modal>('saved');

  protected readonly loaded = signal(false);
  protected readonly operations = signal<Operation[]>([]);
  protected readonly opType = signal<OperationType>('CREDIT');
  protected readonly opAmount = signal('');
  protected readonly opLabel = signal('');
  protected readonly opError = signal('');
  protected readonly saving = signal(false);
  protected readonly savedText = signal('');

  protected readonly typeLabel = accountTypeLabel;
  protected readonly short = shortId;
  protected readonly label = operationLabel;
  protected readonly value = signed;
  protected readonly time = clock;
  protected readonly date = (value: string) => shortDate(value);

  protected readonly selectedAccount = computed(() => {
    const byId = this.account() ? this.directory.account(this.account()!) : undefined;
    if (byId) return byId;
    const customerId = this.customerId();
    return this.directory.accounts().find(account => account.customerId === customerId);
  });
  protected readonly customerId = computed(() => {
    const byAccount = this.account() ? this.directory.account(this.account()!)?.customerId : undefined;
    return byAccount ?? (Number(this.customer()) || this.directory.customers()[0]?.id);
  });
  protected readonly selectedCustomer = computed(() => this.directory.customer(this.customerId()));
  protected readonly customerAccounts = computed(() => this.directory.accounts().filter(account => account.customerId === this.customerId()));

  constructor() {
    effect(() => {
      const account = this.selectedAccount();
      untracked(() => account ? this.loadOperations(account.id) : this.operations.set([]));
    });
  }

  async ngOnInit() {
    await this.directory.refresh();
    this.loaded.set(true);
  }

  protected async reload() {
    this.loaded.set(false);
    await this.directory.refresh();
    this.loaded.set(true);
  }

  protected openOperation() {
    this.opType.set('CREDIT');
    this.opAmount.set('');
    this.opLabel.set('');
    this.opError.set('');
    this.operationModal().show();
  }

  protected saveOperation(event: Event) {
    event.preventDefault();
    const account = this.selectedAccount();
    const amountValue = Number(this.opAmount());
    const label = this.opLabel().trim();
    if (!account || !label || !(amountValue > 0) || Math.round(amountValue * 100) !== amountValue * 100) {
      this.opError.set('Vérifiez le montant et le libellé.');
      return;
    }
    this.saving.set(true);
    this.bank.addOperation(account.id, this.opType(), amountValue, label).subscribe({
      next: async operation => {
        this.saving.set(false);
        this.operationModal().close();
        const sign = operation.type === 'DEBIT' ? '−' : '+';
        this.savedText.set(`${label} · ${sign} ${operation.amount.toLocaleString('fr-FR', { minimumFractionDigits: 2 })} ${account.currency}. Le solde du compte ${this.short(account.id)} a été mis à jour.`);
        this.savedModal().show();
        await this.directory.refresh();
        this.loadOperations(account.id);
      },
      error: err => {
        this.saving.set(false);
        this.opError.set(errorMessage(err, 'L’opération a été refusée. Vérifiez le solde du compte.'));
      }
    });
  }

  protected toDashboard() {
    this.savedModal().close();
    this.router.navigate(['/advisor/dashboard']);
  }

  private loadOperations(accountId: string) {
    this.bank.operations(accountId).subscribe({ next: list => this.operations.set(list), error: () => this.operations.set([]) });
  }
}
