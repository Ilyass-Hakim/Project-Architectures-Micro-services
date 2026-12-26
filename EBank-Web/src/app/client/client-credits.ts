import { Component, OnInit, inject, signal } from '@angular/core';
import { CreditService } from '../core/credit.service';
import { errorMessage } from '../core/format';
import { CreditRequest } from '../core/models';
import { MoneyPipe } from '../core/money.pipe';
import { EmptyState } from '../shared/empty-state';
import { Icon } from '../shared/icon';
import { LoansTable } from '../shared/loans-table';
import { PageTitle } from '../shared/page-title';

@Component({
  selector: 'app-client-credits',
  imports: [MoneyPipe, EmptyState, Icon, LoansTable, PageTitle],
  template: `
    <app-page-title heading="Crédits" sub="Déposez une demande et suivez son traitement." />
    <div class="stack">
      @if (latest()) { <div class="success" role="status">Demande déposée avec succès. Référence <b>{{ latest() }}</b></div> }

      <section class="panel">
        <div class="between head"><h2>{{ review() ? 'Récapitulatif avant dépôt' : 'Nouvelle demande' }}</h2></div>
        @if (review()) {
          <div class="stack">
            <div class="metrics">
              <div><small>Montant demandé</small><h2>{{ amount() | money:'MAD':false:true }}</h2></div>
              <div><small>Durée</small><h2>{{ duration() }} mois</h2></div>
              <div><small>Canal</small><h2>Web</h2></div>
            </div>
            <div class="line">
              <button type="button" class="primary" [disabled]="sending()" (click)="confirm()"><svg i="check" [size]="17"></svg>Confirmer le dépôt</button>
              <button type="button" class="btn" [disabled]="sending()" (click)="review.set(false)">Modifier</button>
            </div>
            @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
          </div>
        } @else {
          <form class="stack" novalidate (submit)="check($event)">
            <div class="fields">
              <label>Montant en MAD
                <input type="number" name="amount" step="0.01" min="1000" max="5000000" placeholder="Ex. 50 000" required
                       [value]="amount() ?? ''" (input)="amount.set(number($event))">
              </label>
              <label>Durée en mois
                <input type="number" name="duration" min="6" max="360" step="1" placeholder="Ex. 24" required
                       [value]="duration() ?? ''" (input)="duration.set(number($event))">
              </label>
              <button class="primary">Vérifier ma demande</button>
            </div>
            <div class="sub">De 1 000 à 5 000 000 MAD sur une durée de 6 à 360 mois.</div>
            @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
          </form>
        }
      </section>

      <section class="panel">
        <div class="between head">
          <h2>Mes demandes</h2>
          <button type="button" class="btn slim" [disabled]="refreshing()" (click)="load()"><svg i="refresh" [size]="17"></svg>{{ refreshing() ? 'Actualisation…' : 'Actualiser' }}</button>
        </div>
        @if (loaded()) {
          <app-loans-table [requests]="requests()" />
        } @else {
          <app-empty [loading]="true" title="Chargement en cours…" />
        }
      </section>
    </div>
  `
})
export class ClientCredits implements OnInit {
  private readonly credits = inject(CreditService);

  protected readonly amount = signal<number | null>(null);
  protected readonly duration = signal<number | null>(null);
  protected readonly review = signal(false);
  protected readonly sending = signal(false);
  protected readonly refreshing = signal(false);
  protected readonly loaded = signal(false);
  protected readonly error = signal('');
  protected readonly latest = signal('');
  protected readonly requests = signal<CreditRequest[]>([]);

  ngOnInit() {
    this.load();
  }

  protected number(event: Event): number | null {
    const value = (event.target as HTMLInputElement).value;
    return value === '' ? null : Number(value);
  }

  protected load() {
    this.refreshing.set(true);
    this.credits.mine().subscribe({
      next: list => {
        this.requests.set([...list].sort((a, b) => b.submittedAt.localeCompare(a.submittedAt)));
        this.loaded.set(true);
        this.refreshing.set(false);
      },
      error: () => { this.loaded.set(true); this.refreshing.set(false); }
    });
  }

  protected check(event: Event) {
    event.preventDefault();
    const amount = this.amount();
    const duration = this.duration();
    const errors: string[] = [];
    if (amount === null || amount < 1000 || amount > 5000000 || Math.round(amount * 100) !== amount * 100) {
      errors.push('Saisissez un montant de 1 000 à 5 000 000 MAD, avec deux décimales au maximum.');
    }
    if (duration === null || !Number.isInteger(duration) || duration < 6 || duration > 360) {
      errors.push('La durée doit être un nombre entier de 6 à 360 mois.');
    }
    this.error.set(errors.join(' '));
    if (errors.length) return;
    this.latest.set('');
    this.review.set(true);
  }

  protected confirm() {
    this.sending.set(true);
    this.credits.submit(this.amount()!, this.duration()!).subscribe({
      next: credit => {
        this.latest.set(credit.reference);
        this.review.set(false);
        this.amount.set(null);
        this.duration.set(null);
        this.sending.set(false);
        this.error.set('');
        this.load();
      },
      error: err => {
        this.error.set(errorMessage(err, 'Le serveur a refusé le dépôt. Vérifiez la demande ou réessayez plus tard.'));
        this.sending.set(false);
      }
    });
  }
}
