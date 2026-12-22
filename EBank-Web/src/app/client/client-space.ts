import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { CreditService } from '../core/credit.service';
import { CreditRequest } from '../core/models';
import { errorMessage, statusLabel } from '../core/format';
import { TelegramLink } from './telegram-link';

@Component({
  selector: 'app-client-space',
  imports: [DatePipe, DecimalPipe, TelegramLink],
  template: `
    <section class="card">
      <h2>Nouvelle demande de crédit</h2>
      @if (!confirming()) {
        <form class="form-row" (submit)="review($event)">
          <label>Montant (MAD)
            <input type="number" min="1000" max="5000000" step="1000" required
                   [value]="amount()" (input)="amount.set(+$any($event.target).value)">
          </label>
          <label>Durée (mois)
            <input type="number" min="6" max="360" required
                   [value]="duration()" (input)="duration.set(+$any($event.target).value)">
          </label>
          <button type="submit">Continuer</button>
        </form>
      } @else {
        <div class="recap">
          <p>Vous demandez un crédit de <strong>{{ amount() | number:'1.0-0' }} MAD</strong>
            sur <strong>{{ duration() }} mois</strong>.</p>
          <div class="actions">
            <button (click)="confirm()" [disabled]="sending()">Confirmer le dépôt</button>
            <button class="ghost" (click)="confirming.set(false)" [disabled]="sending()">Modifier</button>
          </div>
        </div>
      }
      @if (formError()) { <p class="error">{{ formError() }}</p> }
      @if (created(); as credit) {
        <p class="success">Demande enregistrée. Référence : <strong>{{ credit.reference }}</strong></p>
      }
    </section>

    <app-telegram-link />

    <section class="card">
      <div class="card-head">
        <h2>Mes demandes</h2>
        <button class="ghost" (click)="load()">Actualiser</button>
      </div>
      @if (requests().length === 0) {
        <p class="muted">Aucune demande pour le moment.</p>
      } @else {
        <table>
          <thead>
            <tr><th>Référence</th><th>Déposée le</th><th>Canal</th><th class="num">Montant</th>
              <th class="num">Durée</th><th>Statut</th><th>Motif</th></tr>
          </thead>
          <tbody>
            @for (credit of requests(); track credit.reference) {
              <tr>
                <td class="mono">{{ credit.reference }}</td>
                <td>{{ credit.submittedAt | date:'dd/MM/yyyy HH:mm' }}</td>
                <td>{{ credit.channel === 'TELEGRAM' ? 'Telegram' : 'Web' }}</td>
                <td class="num">{{ credit.amount | number:'1.0-0' }} MAD</td>
                <td class="num">{{ credit.durationMonths }} mois</td>
                <td><span class="badge {{ credit.status }}">{{ label(credit.status) }}</span></td>
                <td>{{ credit.decisionReason ?? '' }}</td>
              </tr>
            }
          </tbody>
        </table>
      }
    </section>
  `
})
export class ClientSpace implements OnInit {
  private readonly credits = inject(CreditService);

  protected readonly amount = signal(50000);
  protected readonly duration = signal(24);
  protected readonly confirming = signal(false);
  protected readonly sending = signal(false);
  protected readonly formError = signal('');
  protected readonly created = signal<CreditRequest | null>(null);
  protected readonly requests = signal<CreditRequest[]>([]);
  protected readonly label = statusLabel;

  ngOnInit() {
    this.load();
  }

  protected load() {
    this.credits.mine().subscribe(list => this.requests.set(list));
  }

  protected review(event: Event) {
    event.preventDefault();
    this.created.set(null);
    const amount = this.amount();
    const duration = this.duration();
    if (!(amount >= 1000 && amount <= 5000000)) return this.formError.set('Le montant doit être entre 1 000 et 5 000 000 MAD.');
    if (!(duration >= 6 && duration <= 360)) return this.formError.set('La durée doit être entre 6 et 360 mois.');
    this.formError.set('');
    this.confirming.set(true);
  }

  protected confirm() {
    this.sending.set(true);
    this.credits.submit(this.amount(), this.duration()).subscribe({
      next: credit => {
        this.created.set(credit);
        this.confirming.set(false);
        this.sending.set(false);
        this.load();
      },
      error: err => {
        this.formError.set(errorMessage(err));
        this.sending.set(false);
      }
    });
  }
}
