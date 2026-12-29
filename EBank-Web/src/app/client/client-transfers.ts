import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { ClientSession } from '../core/client-session';
import { accountTypeLabel, clock, errorMessage, shortDate, shortId } from '../core/format';
import { BankAccount, Transfer, TransferLimits } from '../core/models';
import { MoneyPipe } from '../core/money.pipe';
import { TransferService } from '../core/transfer.service';
import { EmptyState } from '../shared/empty-state';
import { Icon } from '../shared/icon';
import { PageTitle } from '../shared/page-title';

const ACCOUNT_NUMBER = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

@Component({
  selector: 'app-client-transfers',
  imports: [MoneyPipe, EmptyState, Icon, PageTitle],
  template: `
    <app-page-title heading="Virements" sub="Transférez de l’argent entre vos comptes ou vers un autre compte E-Bank." />
    <div class="stack">
      @if (done(); as transfer) {
        <div class="success" role="status">Virement effectué. Référence <b>{{ transfer.reference }}</b> · {{ transfer.amount | money:transfer.currency:false:true }}</div>
      }

      <div class="grid">
        <section class="panel">
          <div class="between head"><h2>{{ review() ? 'Récapitulatif avant validation' : 'Nouveau virement' }}</h2>
            <span class="icon indigo"><svg i="transfer" [size]="22"></svg></span></div>

          @if (!session.ready()) {
            <app-empty [loading]="true" title="Chargement en cours…" />
          } @else if (!session.accounts().length) {
            <app-empty icon="wallet" title="Aucun compte rattaché" text="Contactez votre conseiller pour ouvrir un compte." />
          } @else if (review()) {
            <div class="stack">
              <div class="metrics">
                <div><small>Montant</small><h2>{{ amount() | money:sourceAccount()?.currency ?? 'MAD':false:true }}</h2></div>
                <div><small>Compte à débiter</small><b>{{ typeOf(source()) }}</b><small>{{ short(source()) }}</small></div>
                <div><small>Compte à créditer</small><b>{{ destinationLabel() }}</b><small class="ids">{{ destination() }}</small></div>
              </div>
              @if (label()) { <div class="between"><span class="sub">Libellé</span><b>{{ label() }}</b></div> }
              <p class="note">Vérifiez le compte destinataire : un virement validé est exécuté immédiatement et ne peut pas être annulé.</p>
              @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
              <div class="line">
                <button type="button" class="primary" [disabled]="sending()" (click)="confirm()"><svg i="check" [size]="17"></svg>{{ sending() ? 'Virement en cours…' : 'Confirmer le virement' }}</button>
                <button type="button" class="btn" [disabled]="sending()" (click)="edit()">Modifier</button>
              </div>
            </div>
          } @else {
            <form class="stack" novalidate (submit)="check($event)">
              <label>Compte à débiter
                <select name="source" [value]="source()" (change)="source.set(value($event))">
                  @for (account of session.accounts(); track account.id) {
                    <option [value]="account.id">{{ typeLabel(account.type) }} {{ short(account.id) }} · {{ account.balance | money:account.currency:false:true }}</option>
                  }
                </select>
              </label>
              <div class="stack compact">
                <b style="font-size:.89rem">Destinataire</b>
                <div class="tabs" style="width:fit-content">
                  <button type="button" [class.active]="mode() === 'own'" [attr.aria-pressed]="mode() === 'own'" (click)="mode.set('own')">Un de mes comptes</button>
                  <button type="button" [class.active]="mode() === 'other'" [attr.aria-pressed]="mode() === 'other'" (click)="mode.set('other')">Autre compte E-Bank</button>
                </div>
              </div>
              @if (mode() === 'own') {
                <label>Compte à créditer
                  <select name="own" [value]="ownDestination()" (change)="ownDestination.set(value($event))">
                    <option value="">Choisissez un compte</option>
                    @for (account of otherAccounts(); track account.id) {
                      <option [value]="account.id">{{ typeLabel(account.type) }} {{ short(account.id) }}</option>
                    }
                  </select>
                </label>
              } @else {
                <label>Numéro du compte destinataire
                  <input name="external" maxlength="64" autocomplete="off" spellcheck="false" placeholder="Ex. 3447b4e2-33b7-4d0c-99bf-bc96e9be9889"
                         [value]="externalDestination()" (input)="externalDestination.set(value($event).trim())">
                  <small>Le numéro complet figure sur le relevé ou dans la page du compte du bénéficiaire.</small>
                </label>
              }
              <div class="fields">
                <label>Montant en {{ sourceAccount()?.currency ?? 'MAD' }}
                  <input type="number" name="amount" step="0.01" min="0.01" placeholder="Ex. 1 500" [value]="amount() ?? ''" (input)="amount.set(number($event))">
                </label>
                <label>Libellé <small>Facultatif</small>
                  <input name="label" maxlength="100" placeholder="Ex. Loyer de janvier" [value]="label()" (input)="label.set(value($event))">
                </label>
              </div>
              @if (limits(); as l) {
                <div class="sub">Jusqu’à {{ l.maxAmount | money:'MAD':false:true }} par virement et {{ l.dailyLimit | money:'MAD':false:true }} par jour.
                  Déjà viré aujourd’hui : {{ l.sentToday | money:'MAD':false:true }}.</div>
              }
              @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
              <div><button class="primary"><svg i="transfer" [size]="17"></svg>Vérifier le virement</button></div>
            </form>
          }
        </section>

        <section class="panel">
          <div class="between head"><h2>Mes comptes</h2></div>
          @for (account of session.accounts(); track account.id) {
            <div class="navitem">
              <span class="icon" [class.violet]="account.type === 'SAVING_ACCOUNT'"><svg [i]="account.type === 'SAVING_ACCOUNT' ? 'pig' : 'bank'" [size]="20"></svg></span>
              <div><b>{{ typeLabel(account.type) }}</b><small class="ids">{{ account.id }}</small></div>
              <span class="money" style="margin-left:auto">{{ account.balance | money:account.currency }}</span>
            </div>
          }
          <p class="sub" style="margin-top:14px">Communiquez le numéro complet d’un de vos comptes pour recevoir un virement.</p>
        </section>
      </div>

      <section class="panel">
        <div class="between head">
          <h2>Historique des virements</h2>
          <button type="button" class="btn slim" (click)="loadHistory()"><svg i="refresh" [size]="17"></svg>Actualiser</button>
        </div>
        @if (historyError()) {
          <app-empty icon="alert" title="Service indisponible" text="Impossible de charger vos virements pour le moment." />
        } @else if (history().length) {
          <div class="scroll">
            <table>
              <thead><tr><th>Référence</th><th>Date</th><th>Sens</th><th>De</th><th>Vers</th><th>Libellé</th><th>Montant</th></tr></thead>
              <tbody>
                @for (transfer of history(); track transfer.reference) {
                  <tr>
                    <td><b>{{ transfer.reference }}</b></td>
                    <td>{{ date(transfer.createdAt) }} · {{ time(transfer.createdAt) }}</td>
                    <td><span class="badge {{ transfer.direction === 'SENT' ? 'pending' : transfer.direction === 'RECEIVED' ? '' : 'neutral' }}">{{ directionLabel(transfer) }}</span></td>
                    <td>{{ short(transfer.sourceAccountId) }}</td>
                    <td>{{ short(transfer.destinationAccountId) }}</td>
                    <td class="reason">{{ transfer.description || '—' }}</td>
                    <td><span class="money" [class.pos]="transfer.direction === 'RECEIVED'" [class.neg]="transfer.direction === 'SENT'">
                      {{ signedAmount(transfer) | money:transfer.currency:transfer.direction !== 'INTERNAL' }}</span></td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        } @else {
          <app-empty icon="transfer" title="Aucun virement" text="Vos virements émis et reçus apparaîtront ici." />
        }
      </section>
    </div>
  `
})
export class ClientTransfers implements OnInit {
  protected readonly session = inject(ClientSession);
  private readonly transfers = inject(TransferService);

  protected readonly source = signal('');
  protected readonly mode = signal<'own' | 'other'>('own');
  protected readonly ownDestination = signal('');
  protected readonly externalDestination = signal('');
  protected readonly amount = signal<number | null>(null);
  protected readonly label = signal('');
  protected readonly review = signal(false);
  protected readonly sending = signal(false);
  protected readonly error = signal('');
  protected readonly done = signal<Transfer | null>(null);
  protected readonly limits = signal<TransferLimits | null>(null);
  protected readonly history = signal<Transfer[]>([]);
  protected readonly historyError = signal(false);
  private idempotencyKey = '';

  protected readonly typeLabel = accountTypeLabel;
  protected readonly short = shortId;
  protected readonly time = clock;
  protected readonly date = (value: string) => shortDate(value);

  protected readonly sourceAccount = computed(() => this.session.account(this.source()));
  protected readonly otherAccounts = computed(() => this.session.accounts().filter(account => account.id !== this.source()));
  protected readonly destination = computed(() => this.mode() === 'own' ? this.ownDestination() : this.externalDestination());
  protected readonly destinationLabel = computed(() => {
    const own = this.session.account(this.destination());
    return own ? `${accountTypeLabel(own.type)} ${shortId(own.id)}` : 'Autre compte E-Bank';
  });

  async ngOnInit() {
    await this.session.refresh();
    const first = this.session.accounts().find(account => account.type === 'CURRENT_ACCOUNT') ?? this.session.accounts()[0];
    if (first) this.source.set(first.id);
    this.loadLimits();
    this.loadHistory();
  }

  protected value(event: Event): string {
    return (event.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected number(event: Event): number | null {
    const raw = (event.target as HTMLInputElement).value;
    return raw === '' ? null : Number(raw);
  }

  protected typeOf(accountId: string): string {
    return accountTypeLabel(this.session.account(accountId)?.type);
  }

  protected directionLabel(transfer: Transfer): string {
    return { SENT: 'Émis', RECEIVED: 'Reçu', INTERNAL: 'Entre mes comptes' }[transfer.direction];
  }

  protected signedAmount(transfer: Transfer): number {
    return transfer.direction === 'SENT' ? -transfer.amount : transfer.amount;
  }

  protected check(event: Event) {
    event.preventDefault();
    this.done.set(null);
    const problem = this.validate();
    this.error.set(problem);
    if (problem) return;
    this.idempotencyKey = crypto.randomUUID();
    this.review.set(true);
  }

  protected edit() {
    this.review.set(false);
    this.error.set('');
    this.idempotencyKey = '';
  }

  protected confirm() {
    if (!this.idempotencyKey) this.idempotencyKey = crypto.randomUUID();
    this.sending.set(true);
    this.error.set('');
    const description = this.label().trim();
    this.transfers.send({
      sourceAccountId: this.source(),
      destinationAccountId: this.destination(),
      amount: this.amount()!,
      description: description || null
    }, this.idempotencyKey).subscribe({
      next: transfer => {
        this.done.set(transfer);
        this.sending.set(false);
        this.review.set(false);
        this.idempotencyKey = '';
        this.amount.set(null);
        this.label.set('');
        this.ownDestination.set('');
        this.externalDestination.set('');
        this.session.refresh();
        this.loadLimits();
        this.loadHistory();
      },
      error: err => {
        this.sending.set(false);
        this.error.set(errorMessage(err, 'Le virement n’a pas pu être effectué. Réessayez dans quelques instants.'));
        if (err?.status && err.status !== 0 && err.status < 500) this.idempotencyKey = '';
      }
    });
  }

  protected loadHistory() {
    this.transfers.mine().subscribe({
      next: list => { this.history.set(list); this.historyError.set(false); },
      error: () => this.historyError.set(true)
    });
  }

  private loadLimits() {
    this.transfers.limits().subscribe({ next: limits => this.limits.set(limits), error: () => this.limits.set(null) });
  }

  private validate(): string {
    const source: BankAccount | undefined = this.sourceAccount();
    const destination = this.destination();
    const amount = this.amount();
    if (!source) return 'Choisissez le compte à débiter.';
    if (!destination) return this.mode() === 'own' ? 'Choisissez le compte à créditer.' : 'Saisissez le numéro du compte destinataire.';
    if (this.mode() === 'other' && !ACCOUNT_NUMBER.test(destination)) return 'Le numéro de compte doit être au format complet (36 caractères).';
    if (destination === source.id) return 'Le compte destinataire doit être différent du compte à débiter.';
    if (amount === null || !(amount > 0) || Math.abs(amount * 100 - Math.round(amount * 100)) > 1e-6) {
      return 'Saisissez un montant positif, avec deux décimales au maximum.';
    }
    const limits = this.limits();
    if (limits && amount > limits.maxAmount) return `Le montant dépasse le plafond de ${limits.maxAmount} MAD par virement.`;
    if (limits && limits.sentToday + amount > limits.dailyLimit) return 'Ce virement dépasse votre plafond journalier.';
    if (amount > source.balance) return 'Solde insuffisant sur le compte à débiter.';
    return '';
  }
}
