import { Component, ElementRef, HostListener, inject, input, signal } from '@angular/core';
import { Icon } from './icon';

@Component({
  selector: 'app-menu',
  imports: [Icon],
  template: `
    <div class="menuwrap">
      <button type="button" [class]="buttonClass()" [attr.aria-expanded]="open()" (click)="open.set(!open())">
        <ng-content select="[label]" /><svg i="chev" [size]="16"></svg>
      </button>
      <div class="menu" [hidden]="!open()" (click)="open.set(false)"><ng-content /></div>
    </div>
  `
})
export class Menu {
  readonly buttonClass = input('btn');
  protected readonly open = signal(false);
  private readonly host = inject(ElementRef<HTMLElement>);

  @HostListener('document:click', ['$event'])
  protected outside(event: Event) {
    if (!this.host.nativeElement.contains(event.target as Node)) this.open.set(false);
  }

  @HostListener('document:keydown.escape')
  protected escape() {
    this.open.set(false);
  }
}
