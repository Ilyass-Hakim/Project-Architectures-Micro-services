import { Pipe, PipeTransform, inject } from '@angular/core';
import { amount } from './format';
import { Prefs } from './prefs';

@Pipe({ name: 'money', pure: false })
export class MoneyPipe implements PipeTransform {
  private readonly prefs = inject(Prefs);

  transform(value: number | null | undefined, currency = 'MAD', sign = false, ignoreHidden = false): string {
    const suffix = currency ? `\u00a0${currency}` : '';
    if (this.prefs.hidden() && !ignoreHidden) return `••••••${suffix}`;
    if (value === null || value === undefined) return '—';
    const prefix = sign ? (value < 0 ? '−\u00a0' : '+\u00a0') : value < 0 ? '−\u00a0' : '';
    return `${prefix}${amount(Math.abs(value))}${suffix}`;
  }
}
