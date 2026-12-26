import { Component, computed, inject, input, signal } from '@angular/core';
import { MoneyPipe } from '../core/money.pipe';
import { dayKey, longDate, shortDate, signed } from '../core/format';
import { Operation } from '../core/models';
import { Prefs } from '../core/prefs';
import { Icon } from './icon';
import { Menu } from './menu';

interface Point { day: string; v: number; x: number; y: number }

@Component({
  selector: 'app-balance-chart',
  imports: [MoneyPipe, Icon, Menu],
  template: `
    <section class="panel timeline">
      <div class="between head">
        <h2>Évolution du solde</h2>
        <app-menu buttonClass="btn slim">
          <ng-container ngProjectAs="[label]"><svg i="calendar" [size]="16"></svg>{{ range() }} jours</ng-container>
          @for (days of ranges; track days) {
            <button type="button" class="option" [class.active]="days === range()" (click)="range.set(days)">{{ days }} jours</button>
          }
        </app-menu>
      </div>
      @if (extrema()) {
        <div class="extrema"><span>Plus bas <b>{{ min() | money }}</b></span><span>Plus haut <b>{{ max() | money }}</b></span></div>
      }
      <div class="plotbox">
        <div id="plot" role="slider" tabindex="0" aria-label="Solde par jour" aria-valuemin="1"
             [attr.aria-valuemax]="points().length" [attr.aria-valuenow]="current() + 1"
             [attr.aria-valuetext]="valueText()"
             (pointermove)="pointer($event)" (pointerdown)="pointer($event)" (pointerleave)="hover.set(null)"
             (blur)="hover.set(null)" (keydown)="key($event)">
          @for (tick of axis(); track $index) {
            <div class="dash" [style.top.%]="$index * 25"><span>{{ prefs.hidden() ? '—' : tick }}</span></div>
          }
          @if (!prefs.hidden()) {
            <svg viewBox="0 0 100 100" preserveAspectRatio="none" aria-hidden="true" class="trace">
              <defs><linearGradient id="wash" x1="0" y1="0" x2="0" y2="1">
                <stop stop-color="#4167ff" stop-opacity=".26" /><stop offset="1" stop-color="#446fff" stop-opacity=".01" />
              </linearGradient></defs>
              <path [attr.d]="line() + 'V100H0Z'" fill="url(#wash)" />
              <path [attr.d]="line()" class="traceLine" stroke="#345bf5" stroke-width="2.8" stroke-linejoin="round"
                    stroke-linecap="round" vector-effect="non-scaling-stroke" fill="none" />
            </svg>
            <div id="cursor" [class.inspecting]="hover() !== null" [style.left.%]="point().x" [style.top.%]="point().y"><i></i></div>
            @if (hover() !== null) {
              <div id="hint" [style.left.%]="hintX()" [style.top]="hintTop()" [style.transform]="hintShift()">
                <small>{{ day(point().day) }}</small><b>{{ point().v | money }}</b>
              </div>
            }
          }
          <div class="dayline">
            @for (label of dates(); track $index) { <span [style.left.%]="label.x">{{ label.text }}</span> }
          </div>
        </div>
      </div>
    </section>
  `
})
export class BalanceChart {
  readonly operations = input.required<Operation[]>();
  readonly balance = input.required<number>();
  readonly extrema = input(false);

  protected readonly prefs = inject(Prefs);
  protected readonly ranges = [7, 30, 90, 180];
  protected readonly range = signal(30);
  protected readonly hover = signal<number | null>(null);
  private readonly money = new MoneyPipe();

  protected readonly points = computed<Point[]>(() => {
    const count = this.range();
    const ops = this.operations();
    let balance = this.balance();
    const now = new Date();
    const series: Point[] = [];
    for (let i = 0; i < count; i++) {
      const key = dayKey(new Date(now.getFullYear(), now.getMonth(), now.getDate() - i));
      series.unshift({ day: key, v: balance, x: 0, y: 0 });
      balance -= ops.filter(op => op.operationDate.startsWith(key)).reduce((sum, op) => sum + signed(op), 0);
    }
    const { low, step } = this.scale(series.map(point => point.v));
    series.forEach((point, index) => {
      point.x = (100 * index) / (count - 1);
      point.y = 100 - (100 * (point.v - low)) / (4 * step);
    });
    return series;
  });

  protected readonly min = computed(() => Math.min(...this.points().map(point => point.v)));
  protected readonly max = computed(() => Math.max(...this.points().map(point => point.v)));

  protected readonly axis = computed(() => {
    const { low, step } = this.scale(this.points().map(point => point.v));
    return [4, 3, 2, 1, 0].map(n => (low + n * step).toLocaleString('fr-FR', { maximumFractionDigits: 1 }));
  });

  protected readonly line = computed(() => {
    const series = this.points();
    let path = `M0 ${series[0].y}`;
    series.slice(1).forEach((point, index) => {
      const previous = series[index];
      const f = (point.x - previous.x) * 0.38;
      path += ` C${previous.x + f} ${previous.y} ${point.x - f} ${point.y} ${point.x} ${point.y}`;
    });
    return path;
  });

  protected readonly dates = computed(() => {
    const series = this.points();
    return [0, 1, 2, 3, 4, 5].map(i => {
      const point = series[Math.round((i * (series.length - 1)) / 5)];
      return { x: point.x, text: shortDate(point.day, { day: 'numeric', month: 'short' }).replace('.', '') };
    });
  });

  protected readonly current = computed(() => this.hover() ?? this.points().length - 1);
  protected readonly point = computed(() => this.points()[this.current()]);
  protected readonly valueText = computed(() =>
    `${longDate(this.point().day)} : ${this.money.transform(this.point().v)}`);
  protected readonly hintX = computed(() => Math.min(88, Math.max(12, this.point().x)));
  protected readonly hintTop = computed(() => this.point().y < 40 ? `calc(${this.point().y}% + 16px)` : `calc(${this.point().y}% - 15px)`);
  protected readonly hintShift = computed(() => this.point().y < 40 ? 'translateX(-50%)' : 'translate(-50%, -100%)');

  protected day(key: string): string {
    return shortDate(key);
  }

  protected pointer(event: PointerEvent) {
    const box = (event.currentTarget as HTMLElement).getBoundingClientRect();
    const index = Math.round(((this.points().length - 1) * (event.clientX - box.left)) / box.width);
    this.hover.set(Math.min(this.points().length - 1, Math.max(0, index)));
  }

  protected key(event: KeyboardEvent) {
    const last = this.points().length - 1;
    const now = this.current();
    const next: Record<string, number | null> = { ArrowLeft: now - 1, ArrowRight: now + 1, Home: 0, End: last, Escape: null };
    if (!(event.key in next)) return;
    event.preventDefault();
    const value = next[event.key];
    this.hover.set(value === null ? null : Math.min(last, Math.max(0, value)));
  }

  private scale(values: number[]) {
    const min = Math.min(...values);
    const max = Math.max(...values);
    const rough = Math.max(25, (max - min) / 4);
    const power = 10 ** Math.floor(Math.log10(rough));
    let step = [1, 1.5, 2, 2.5, 3, 4, 5, 6, 7, 8, 9, 10].map(n => n * power).find(n => n >= rough) ?? 10 * power;
    step = Math.ceil(step / (power * 0.5)) * (power * 0.5);
    const low = Math.floor((min - 0.12 * step) / (power * 0.5)) * power * 0.5;
    while (low + 4 * step < max + 0.12 * step) step += power * 0.5;
    return { low, step };
  }
}
