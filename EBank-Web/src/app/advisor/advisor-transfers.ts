import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Directory } from '../core/directory';
import { clock, shortDate, shortId } from '../core/format';
import { Transfer } from '../core/models';
import { MoneyPipe } from '../core/money.pipe';
import { TransferService } from '../core/transfer.service';
import { EmptyState } from '../shared/empty-state';
import { Icon } from '../shared/icon';
import { PageTitle } from '../shared/page-title';

@Component({
  selector: 'app-advisor-transfers',
  imports: [RouterLink, MoneyPipe, EmptyState, Icon, PageTitle],
  template: `
    <app-page-title heading="Virements" sub="Suivez les virements effectués par les clients." />
    <div class="stack">
      <div class="metrics">
        <div class="panel metric"><div class="row"><svg i="transfer"></svg>Virements</div><b class="number">{{ transfers().length }}</b></div>
        <div class="panel metric"><div class="row"><svg i="bars"></svg>Montant total</div><b class="number">{{ total() | money:'MAD':false:true }}</b></div>
        <div class="panel metric"><div class="row"><svg i="calendar"></svg>Aujourd’hui</div><b class="number">{{ today() }}</b></div>
      </div>
      <section class="panel">
        <div class="between head">
          <h2>Tous les virements</h2>
          <button type="button" class="btn slim" (click)="load()"><svg i="refresh" [size]="17"></svg>Actualiser</button>
        </div>
        @if (!loaded()) {
          <app-empty [loading]="true" title="Chargement en cours…" />
        } @else if (error()) {
          <app-empty icon="alert" title="Service indisponible" text="Impossible de charger les virements pour le moment." />
        } @else if (transfers().length) {
          <div class="scroll">
            <table>
              <thead><tr><th>Référence</th><th>Date</th><th>Compte débité</th><th>Compte crédité</th><th>Libellé</th><th>Montant</th></tr></thead>
              <tbody>
                @for (transfer of transfers(); track transfer.reference) {
                  <tr>
                    <td><b>{{ transfer.reference }}</b></td>
                    <td>{{ date(transfer.createdAt) }} · {{ time(transfer.createdAt) }}</td>
                    <td><a class="text" routerLink="/advisor/clients" [queryParams]="{ account: transfer.sourceAccountId }">{{ short(transfer.sourceAccountId) }}</a>
                      <small>{{ owner(transfer.sourceAccountId) }}</small></td>
                    <td><a class="text" routerLink="/advisor/clients" [queryParams]="{ account: transfer.destinationAccountId }">{{ short(transfer.destinationAccountId) }}</a>
                      <small>{{ owner(transfer.destinationAccountId) }}</small></td>
                    <td class="reason">{{ transfer.description || '—' }}</td>
                    <td><b>{{ transfer.amount | money:transfer.currency:false:true }}</b></td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        } @else {
          <app-empty icon="transfer" title="Aucun virement" text="Les virements des clients apparaîtront ici." />
        }
      </section>
    </div>
  `
})
export class AdvisorTransfers implements OnInit {
  private readonly api = inject(TransferService);
  private readonly directory = inject(Directory);

  protected readonly transfers = signal<Transfer[]>([]);
  protected readonly loaded = signal(false);
  protected readonly error = signal(false);
  protected readonly short = shortId;
  protected readonly time = clock;
  protected readonly date = (value: string) => shortDate(value);
  protected readonly total = computed(() => this.transfers().reduce((sum, transfer) => sum + transfer.amount, 0));
  protected readonly today = computed(() => {
    const key = new Date().toLocaleDateString('sv-SE');
    return this.transfers().filter(transfer => transfer.createdAt.startsWith(key)).length;
  });

  ngOnInit() {
    this.directory.refresh();
    this.load();
  }

  protected load() {
    this.api.all().subscribe({
      next: list => { this.transfers.set(list); this.loaded.set(true); this.error.set(false); },
      error: () => { this.error.set(true); this.loaded.set(true); }
    });
  }

  protected owner(accountId: string): string {
    const account = this.directory.account(accountId);
    return account ? this.directory.customerName(account.customerId) : '';
  }
}
