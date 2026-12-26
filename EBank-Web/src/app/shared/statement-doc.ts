import { Component, computed, inject, input, signal } from '@angular/core';
import { MoneyPipe } from '../core/money.pipe';
import { accountTypeLabel, clock, monthLabel, operationLabel, shortDate } from '../core/format';
import { AccountType, Statement } from '../core/models';
import { StatementService } from '../core/statement.service';
import { Brand } from './brand-mark';
import { Icon } from './icon';

@Component({
  selector: 'app-statement-doc',
  imports: [MoneyPipe, Brand, Icon],
  template: `
    @let s = statement();
    <article class="panel doc">
      <div class="between"><app-brand />
        <div class="line noprint">
          <button type="button" class="primary" [disabled]="downloading()" (click)="download()"><svg i="download" [size]="17"></svg>{{ downloading() ? 'Téléchargement…' : 'Télécharger (PDF)' }}</button>
          <button type="button" class="btn slim" (click)="print()"><svg i="print" [size]="17"></svg>Imprimer</button>
        </div>
      </div>
      @if (downloadError()) { <p class="error noprint" role="alert" style="margin-top:12px">{{ downloadError() }}</p> }
      <hr>
      <div class="between">
        <div><h2>Relevé de compte</h2><b class="pos">{{ month(s.period) }}</b></div>
        <small>Édité le {{ date(s.generatedAt) }} à {{ time(s.generatedAt) }}</small>
      </div>
      <hr>
      <div class="split">
        <div><small>Titulaire</small><strong>{{ holder() }}</strong><div class="sub ids">{{ email() }}</div></div>
        <div><small>Compte · {{ s.currency }}</small><strong>{{ type() }}</strong><div class="sub ids">{{ s.accountId }}</div></div>
      </div>
      <div class="metrics" style="margin:22px 0">
        <div><small>Solde d’ouverture</small><b>{{ s.openingBalance | money:'' }}</b></div>
        <div><small>Total des crédits</small><b>{{ s.totalCredit | money:'' }}</b></div>
        <div><small>Total des débits</small><b>{{ s.totalDebit | money:'' }}</b></div>
        <div><small>Solde de clôture</small><b>{{ s.closingBalance | money:'' }}</b></div>
      </div>
      <div class="scroll">
        <table>
          <thead><tr><th>Date</th><th>Libellé</th><th>Débit</th><th>Crédit</th><th>Solde</th></tr></thead>
          <tbody>
            <tr class="total"><td colspan="4">Solde d’ouverture</td><td class="right">{{ s.openingBalance | money:'' }}</td></tr>
            @for (line of s.lines; track $index) {
              <tr>
                <td>{{ day(line.operationDate) }}</td>
                <td style="white-space:normal;overflow-wrap:anywhere">{{ label(line) }}</td>
                <td class="right">{{ line.type === 'DEBIT' ? (line.amount | money:'') : '—' }}</td>
                <td class="right">{{ line.type === 'CREDIT' ? (line.amount | money:'') : '—' }}</td>
                <td class="right">{{ line.balanceAfter | money:'' }}</td>
              </tr>
            }
            <tr class="total"><td colspan="4">Solde de clôture</td><td class="right">{{ s.closingBalance | money:'' }}</td></tr>
          </tbody>
        </table>
      </div>
      <hr>
      <div class="between sub">
        <span>{{ s.operationsCount }} opération{{ s.operationsCount === 1 ? '' : 's' }} sur la période</span>
        <b>Montants en {{ s.currency }}</b>
      </div>
    </article>
  `
})
export class StatementDoc {
  readonly statement = input.required<Statement>();
  readonly holder = input('');
  readonly email = input('');
  readonly accountType = input<AccountType | undefined>(undefined);

  private readonly statements = inject(StatementService);
  protected readonly downloading = signal(false);
  protected readonly downloadError = signal('');

  protected readonly type = computed(() => accountTypeLabel(this.accountType()));
  protected readonly month = monthLabel;
  protected readonly date = shortDate;
  protected readonly time = clock;
  protected readonly label = operationLabel;

  protected day(value: string): string {
    return shortDate(value, { day: '2-digit', month: '2-digit' });
  }

  protected print() {
    window.print();
  }

  protected download() {
    const statement = this.statement();
    this.downloading.set(true);
    this.downloadError.set('');
    this.statements.pdf(statement.id).subscribe({
      next: response => {
        const disposition = response.headers.get('Content-Disposition') ?? '';
        const filename = /filename="?([^";]+)"?/.exec(disposition)?.[1] ?? `releve-${statement.period}.pdf`;
        const url = URL.createObjectURL(response.body!);
        const link = document.createElement('a');
        link.href = url;
        link.download = filename;
        link.click();
        setTimeout(() => URL.revokeObjectURL(url), 1000);
        this.downloading.set(false);
      },
      error: () => {
        this.downloadError.set('Le relevé n’a pas pu être téléchargé. Réessayez dans quelques instants.');
        this.downloading.set(false);
      }
    });
  }
}
