import { Component, ElementRef, input, viewChild } from '@angular/core';
import { Icon } from './icon';

@Component({
  selector: 'app-modal',
  imports: [Icon],
  template: `
    <dialog #dialog>
      <div class="between head"><h2>{{ title() }}</h2>
        <button type="button" class="close" aria-label="Fermer" (click)="close()"><svg i="x"></svg></button>
      </div>
      <ng-content />
    </dialog>
  `
})
export class Modal {
  readonly title = input('');
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  show() {
    if (!this.dialog().nativeElement.open) this.dialog().nativeElement.showModal();
  }

  close() {
    this.dialog().nativeElement.close();
  }
}
