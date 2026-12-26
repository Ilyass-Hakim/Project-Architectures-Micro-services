import { Component, input } from '@angular/core';
import { Icon } from './icon';

@Component({
  selector: 'app-empty',
  imports: [Icon],
  template: `
    <div class="empty">
      @if (loading()) { <span class="spinner"></span> } @else { <span class="icon"><svg [i]="icon()" [size]="22"></svg></span> }
      <h3>{{ title() }}</h3>
      @if (text()) { <p class="sub">{{ text() }}</p> }
      <ng-content />
    </div>
  `
})
export class EmptyState {
  readonly title = input.required<string>();
  readonly text = input('');
  readonly icon = input('file');
  readonly loading = input(false);
}
