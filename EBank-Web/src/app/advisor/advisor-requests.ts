import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { CreditService } from '../core/credit.service';
import { CreditRequest, CreditStatus } from '../core/models';
import { errorMessage, statusLabel } from '../core/format';

@Component({
  selector: 'app-advisor-requests',
  imports: [DatePipe, DecimalPipe],
  template: `
    <section class="card">
      <div class="card-head">
        <h2>Demandes de crédit</h2>
        <div class="filters">
          <label>Statut
            <select [value]="status()" (change)="status.set($any($event.target).value); load()">
              <option value="">Tous</option>
              <option value="PENDING">En attente</option>
              <option value="ACCEPTED">Acceptées</option>
              <option value="REJECTED">Refusées</option>
            </select>
          </label>
          <label>Du <input type="date" [value]="from()" (change)="from.set($any($event.target).value); load()"></label>
          <label>Au <input type="date" [value]="to()" (change)="to.set($any($event.target).value); load()"></label>
          <button class="ghost" (click)="load()">Actualiser</button>
        </div>
      </div>
      @if (error()) { <p class="error">{{ error() }}</p> }
      <table>
        <thead>
          <tr><th>Référence</th><th>Client</th><th>Déposée le</th><th>Canal</th><th class="num">Montant</th>
            <th class="num">Durée</th><th>Statut</th><th>Décision</th></tr>
        </thead>
        <tbody>
          @for (credit of requests(); track credit.reference) {
            <tr>
              <td class="mono">{{ credit.reference }}</td>
              <td>#{{ credit.customerId }}</td>
              <td>{{ credit.submittedAt | date:'dd/MM/yyyy HH:mm' }}</td>
              <td>{{ credit.channel === 'TELEGRAM' ? 'Telegram' : 'Web' }}</td>
              <td class="num">{{ credit.amount | number:'1.0-0' }} MAD</td>
              <td class="num">{{ credit.durationMonths }} mois</td>
              <td><span class="badge {{ credit.status }}">{{ label(credit.status) }}</span></td>
              <td>
                @if (credit.status === 'PENDING') {
                  @if (editing() === credit.reference) {
                    <div class="decision">
                      <input placeholder="Motif (obligatoire pour un refus)" [value]="reason()"
                             (input)="reason.set($any($event.target).value)">
                      <button (click)="decide(credit, 'ACCEPTED')">Accepter</button>
                      <button class="danger" (click)="decide(credit, 'REJECTED')">Refuser</button>
                      <button class="ghost" (click)="editing.set(null)">Annuler</button>
                    </div>
                  } @else {
                    <button class="ghost" (click)="startDecision(credit)">Traiter</button>
                  }
                } @else {
                  <span class="muted">{{ credit.decidedAt | date:'dd/MM HH:mm' }} {{ credit.decisionReason ?? '' }}</span>
                }
              </td>
            </tr>
          } @empty {
            <tr><td colspan="8" class="muted">Aucune demande.</td></tr>
          }
        </tbody>
      </table>
    </section>
  `
})
export class AdvisorRequests implements OnInit {
  private readonly credits = inject(CreditService);

  protected readonly requests = signal<CreditRequest[]>([]);
  protected readonly status = signal<CreditStatus | ''>('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly editing = signal<string | null>(null);
  protected readonly reason = signal('');
  protected readonly error = signal('');
  protected readonly label = statusLabel;

  ngOnInit() {
    this.load();
  }

  protected load() {
    this.credits.search(this.status(), this.from(), this.to()).subscribe({
      next: list => this.requests.set(list),
      error: err => this.error.set(errorMessage(err))
    });
  }

  protected startDecision(credit: CreditRequest) {
    this.error.set('');
    this.reason.set('');
    this.editing.set(credit.reference);
  }

  protected decide(credit: CreditRequest, decision: 'ACCEPTED' | 'REJECTED') {
    if (decision === 'REJECTED' && !this.reason().trim()) {
      this.error.set('Indiquez le motif du refus.');
      return;
    }
    this.credits.decide(credit.reference, decision, this.reason().trim()).subscribe({
      next: () => {
        this.editing.set(null);
        this.error.set('');
        this.load();
      },
      error: err => this.error.set(errorMessage(err))
    });
  }
}
