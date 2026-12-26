import { Component, OnInit, inject, signal, viewChild } from '@angular/core';
import { CreditService } from '../core/credit.service';
import { Directory } from '../core/directory';
import { errorMessage } from '../core/format';
import { CreditRequest, CreditStatus } from '../core/models';
import { MoneyPipe } from '../core/money.pipe';
import { EmptyState } from '../shared/empty-state';
import { Icon } from '../shared/icon';
import { LoansTable } from '../shared/loans-table';
import { Modal } from '../shared/modal';
import { PageTitle } from '../shared/page-title';

@Component({
  selector: 'app-advisor-requests',
  imports: [MoneyPipe, EmptyState, Icon, LoansTable, Modal, PageTitle],
  template: `
    <app-page-title heading="Demandes de crédit" sub="Consultez les dossiers et traitez les demandes en attente." />
    <div class="stack">
      <div class="panel">
        <form class="fields" (submit)="apply($event)">
          <label>Statut
            <select name="status" [value]="status()" (change)="status.set($any($event.target).value)">
              <option value="">Tous</option><option value="PENDING">En attente</option>
              <option value="ACCEPTED">Acceptées</option><option value="REJECTED">Refusées</option>
            </select>
          </label>
          <label>Déposé entre le<input type="date" name="start" [value]="start()" (input)="start.set($any($event.target).value)"></label>
          <label>Et le<input type="date" name="end" [value]="end()" (input)="end.set($any($event.target).value)"></label>
          <button class="primary"><svg i="filter" [size]="17"></svg>Filtrer</button>
          <button type="button" class="lite" (click)="reset()">Effacer</button>
        </form>
        @if (filterError()) { <br><p class="error" role="alert">{{ filterError() }}</p> }
      </div>
      <section class="panel">
        <div class="between head">
          <h2>Demandes de crédit</h2>
          <button type="button" class="btn slim" [disabled]="refreshing()" (click)="load()"><svg i="refresh" [size]="17"></svg>{{ refreshing() ? 'Actualisation…' : 'Actualiser' }}</button>
        </div>
        @if (loadError()) {
          <app-empty icon="alert" title="Service indisponible" text="Impossible de charger les demandes pour le moment.">
            <button type="button" class="primary" (click)="load()"><svg i="refresh" [size]="17"></svg>Réessayer</button>
          </app-empty>
        } @else if (loaded()) {
          <app-loans-table [requests]="requests()" [admin]="true" [name]="name" (process)="open($event)" />
        } @else {
          <app-empty [loading]="true" title="Chargement en cours…" />
        }
      </section>
    </div>

    <app-modal #decision title="Traiter la demande">
      @if (current(); as request) {
        <div class="stack">
          <p class="note"><b>{{ name(request.customerId) }}</b> · {{ request.reference }}<br>{{ request.amount | money:'MAD':false:true }} sur {{ request.durationMonths }} mois</p>
          <label>Motif
            <textarea placeholder="Obligatoire en cas de refus" maxlength="240" [value]="reason()" (input)="reason.set($any($event.target).value)"></textarea>
          </label>
          <small>Une fois enregistrée, la décision est définitive.</small>
          @if (decisionError()) { <p class="error" role="alert">{{ decisionError() }}</p> }
          <div class="line">
            <button type="button" class="primary" [disabled]="sending()" (click)="decide('ACCEPTED')"><svg i="check" [size]="17"></svg>Accepter</button>
            <button type="button" class="danger" [disabled]="sending()" (click)="decide('REJECTED')"><svg i="x" [size]="17"></svg>Refuser</button>
            <button type="button" class="btn" (click)="decisionModal().close()">Annuler</button>
          </div>
        </div>
      }
    </app-modal>
  `
})
export class AdvisorRequests implements OnInit {
  private readonly credits = inject(CreditService);
  private readonly directory = inject(Directory);
  protected readonly decisionModal = viewChild.required<Modal>('decision');

  protected readonly requests = signal<CreditRequest[]>([]);
  protected readonly status = signal<CreditStatus | ''>('');
  protected readonly start = signal('');
  protected readonly end = signal('');
  protected readonly loaded = signal(false);
  protected readonly refreshing = signal(false);
  protected readonly loadError = signal(false);
  protected readonly filterError = signal('');
  protected readonly current = signal<CreditRequest | null>(null);
  protected readonly reason = signal('');
  protected readonly decisionError = signal('');
  protected readonly sending = signal(false);

  protected readonly name = (id: number) => this.directory.customerName(id);

  ngOnInit() {
    this.directory.load();
    this.load();
  }

  protected apply(event: Event) {
    event.preventDefault();
    if (this.start() && this.end() && this.start() > this.end()) {
      this.filterError.set('La date de fin doit être postérieure ou égale à la date de début.');
      return;
    }
    this.filterError.set('');
    this.load();
  }

  protected reset() {
    this.status.set('');
    this.start.set('');
    this.end.set('');
    this.filterError.set('');
    this.load();
  }

  protected load() {
    this.refreshing.set(true);
    this.credits.search(this.status(), this.start(), this.end()).subscribe({
      next: list => {
        this.requests.set([...list].sort((a, b) => b.submittedAt.localeCompare(a.submittedAt)));
        this.loaded.set(true);
        this.loadError.set(false);
        this.refreshing.set(false);
      },
      error: () => { this.loadError.set(true); this.refreshing.set(false); }
    });
  }

  protected open(request: CreditRequest) {
    this.current.set(request);
    this.reason.set('');
    this.decisionError.set('');
    this.decisionModal().show();
  }

  protected decide(decision: 'ACCEPTED' | 'REJECTED') {
    const request = this.current();
    if (!request) return;
    const reason = this.reason().trim();
    if (decision === 'REJECTED' && !reason) {
      this.decisionError.set('Le motif est obligatoire pour un refus.');
      return;
    }
    this.sending.set(true);
    this.credits.decide(request.reference, decision, reason).subscribe({
      next: () => {
        this.sending.set(false);
        this.decisionModal().close();
        this.load();
      },
      error: err => {
        this.sending.set(false);
        this.decisionError.set(errorMessage(err, 'Cette demande a déjà été traitée.'));
      }
    });
  }
}
