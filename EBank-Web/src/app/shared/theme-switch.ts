import { Component, computed, inject } from '@angular/core';
import { Prefs } from '../core/prefs';
import { Icon } from './icon';

@Component({
  selector: 'app-theme-switch',
  imports: [Icon],
  template: `
    <button type="button" class="themeSwitch" [attr.aria-label]="label()" [title]="label()" (click)="prefs.toggleTheme()">
      <svg [i]="prefs.dark() ? 'sun' : 'moon'" [size]="21"></svg>
    </button>
  `
})
export class ThemeSwitch {
  protected readonly prefs = inject(Prefs);
  protected readonly label = computed(() => this.prefs.dark() ? 'Passer au mode clair' : 'Passer au mode sombre');
}
