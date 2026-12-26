import { Component, input, output } from '@angular/core';
import { MoneyPipe } from '../core/money.pipe';
import { shortDate, statusClass, statusLabel } from '../core/format';
import { CreditRequest } from '../core/models';
import { EmptyState } from './empty-state';
import { Icon } from './icon';

@Component({
  selector: 'app-loans-table',
  imports: [MoneyPipe, EmptyState, Icon],
  template: `
    @if (!requests().length) {
      <app-empty icon="loan" title="Aucune demande"
                 [text]="admin() ? 'Essayez une autre période ou un autre statut.' : 'Utilisez le formulaire pour déposer votre première demande.'" />
    } @else {
      <div class="scroll">
        <table>
          <thead><tr>
            <th>Référence</th>@if (admin()) { <th>Client</th> }<th>Dépôt</th><th>Canal</th><th>Montant</th><th>Durée</th><th>Statut</th>
            <th>{{ admin() ? 'Décision' : 'Motif' }}</th>
          </tr></thead>
          <tbody>
            @for (request of requests(); track request.reference) {
              <tr>
                <td><b>{{ request.reference }}</b></td>
                @if (admin()) { <td>{{ name()(request.customerId) }}<small>N° {{ request.customerId }}</small></td> }
                <td>{{ date(request.submittedAt) }}</td>
                <td><span class="row"><svg [i]="request.channel === 'WEB' ? 'screen' : 'send'" [size]="15"></svg>{{ request.channel === 'WEB' ? 'Web' : 'Telegram' }}</span></td>
                <td><b>{{ request.amount | money:'MAD':false:true }}</b></td>
                <td>{{ request.durationMonths }} mois</td>
                <td><span class="badge {{ cls(request.status) }}">{{ status(request.status) }}</span></td>
                <td class="reason">
                  @if (request.status !== 'PENDING') {
                    @if (admin() && request.decidedAt) { <small>{{ date(request.decidedAt) }}</small> }
                    {{ request.decisionReason || '—' }}
                  } @else if (admin()) {
                    <button type="button" class="btn slim" (click)="process.emit(request)">Traiter</button>
                  } @else { — }
                </td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    }
  `
})
export class LoansTable {
  readonly requests = input.required<CreditRequest[]>();
  readonly admin = input(false);
  readonly name = input<(id: number) => string>(id => `Client n° ${id}`);
  readonly process = output<CreditRequest>();

  protected readonly date = (value: string) => shortDate(value);
  protected readonly status = statusLabel;
  protected readonly cls = statusClass;
}
