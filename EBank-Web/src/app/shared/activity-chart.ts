import { Component, computed, inject, input, signal } from '@angular/core';
import { MoneyPipe } from '../core/money.pipe';
import { monthKey, monthLabel } from '../core/format';
import { Operation } from '../core/models';
import { Prefs } from '../core/prefs';
import { Menu } from './menu';

@Component({
  selector: 'app-activity-chart',
  imports: [MoneyPipe, Menu],
  template: `
    <section class="panel activity">
      <div class="between head">
        <h2>Activité du mois</h2>
        <app-menu buttonClass="btn slim">
          <ng-container ngProjectAs="[label]">{{ label(month()) }}</ng-container>
          @for (option of months; track option) {
            <button type="button" class="option" [class.active]="option === month()" (click)="month.set(option)">{{ label(option) }}</button>
          }
        </app-menu>
      </div>
      <div class="line legend"><span>Entrées</span><span>Sorties</span></div>
      <div class="graph">
        <div class="scale">
          @for (n of [4, 3, 2, 1, 0]; track n) { <div><span>{{ prefs.hidden() ? '—' : tick(n) }}</span></div> }
        </div>
        <div class="bars">
          @for (bar of bars(); track bar.label) {
            <div class="group" tabindex="0">
              <i [style.height.%]="prefs.hidden() ? 0 : (bar.credit * 25) / step()"></i>
              <i [style.height.%]="prefs.hidden() ? 0 : (bar.debit * 25) / step()"></i>
              <small>{{ bar.label }}</small>
              <span class="tip">Entrées &nbsp; {{ bar.credit | money }}<br>Sorties &nbsp; {{ bar.debit | money }}</span>
            </div>
          }
        </div>
      </div>
    </section>
  `
})
export class ActivityChart {
  readonly operations = input.required<Operation[]>();

  protected readonly prefs = inject(Prefs);
  protected readonly months = [0, -1, -2, -3, -4, -5, -6].map(offset => monthKey(offset));
  protected readonly month = signal(monthKey(0));
  protected readonly label = monthLabel;

  protected readonly bars = computed(() => {
    const month = this.month();
    const days = new Date(+month.slice(0, 4), +month.slice(5), 0).getDate();
    const ops = this.operations().filter(op => op.operationDate.startsWith(month));
    return [1, 6, 11, 16, 21].map((start, index) => {
      const end = index === 4 ? days : start + 4;
      const slice = ops.filter(op => +op.operationDate.slice(8, 10) >= start && +op.operationDate.slice(8, 10) <= end);
      return {
        label: `${start}–${end}`,
        credit: slice.filter(op => op.type === 'CREDIT').reduce((sum, op) => sum + op.amount, 0),
        debit: slice.filter(op => op.type === 'DEBIT').reduce((sum, op) => sum + op.amount, 0)
      };
    });
  });

  protected readonly step = computed(() => {
    const max = Math.max(4000, ...this.bars().flatMap(bar => [bar.credit, bar.debit]));
    return Math.ceil(max / 4000) * 1000;
  });

  protected tick(n: number): string {
    return (n * this.step()).toLocaleString('fr-FR');
  }
}
