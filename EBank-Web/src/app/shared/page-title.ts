import { Component, input } from '@angular/core';
import { Identity } from './identity';
import { ThemeSwitch } from './theme-switch';

@Component({
  selector: 'app-page-title',
  imports: [Identity, ThemeSwitch],
  template: `
    <div class="title between">
      <div><h1>{{ heading() }}</h1>@if (sub()) { <p class="sub">{{ sub() }}</p> }</div>
      <div class="tools"><ng-content /><app-theme-switch /><app-identity /></div>
    </div>
  `
})
export class PageTitle {
  readonly heading = input.required<string>();
  readonly sub = input('');
}
