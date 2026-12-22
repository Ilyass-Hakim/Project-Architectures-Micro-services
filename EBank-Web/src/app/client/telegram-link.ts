import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { CreditService } from '../core/credit.service';
import { TelegramLinkCode, TelegramLinkStatus } from '../core/models';
import { errorMessage } from '../core/format';

@Component({
  selector: 'app-telegram-link',
  imports: [DatePipe],
  template: `
    <section class="card">
      <div class="card-head">
        <h2>Telegram</h2>
        @if (status()?.linked) { <span class="badge ACCEPTED">Lié</span> }
      </div>
      @if (status()?.linked) {
        <p>Votre compte Telegram est lié depuis le {{ status()!.linkedAt | date:'dd/MM/yyyy HH:mm' }}.
          Vous pouvez déposer et suivre vos demandes de crédit avec le bot E-Bank.</p>
        <div class="actions">
          <button class="ghost" (click)="newCode()">Lier un autre compte</button>
          <button class="ghost" (click)="unlink()">Délier</button>
        </div>
      } @else {
        <p>Liez votre compte Telegram pour déposer et suivre vos demandes de crédit avec le bot E-Bank.</p>
        <button (click)="newCode()">Générer un code de liaison</button>
      }
      @if (code(); as linkCode) {
        <p class="success">Envoyez <strong class="mono">/lier {{ linkCode.code }}</strong> au bot E-Bank sur Telegram.
          Code valable 10 minutes, utilisable une seule fois.</p>
        <button class="ghost" (click)="refresh()">J'ai envoyé le code</button>
      }
      @if (error()) { <p class="error">{{ error() }}</p> }
    </section>
  `
})
export class TelegramLink implements OnInit {
  private readonly credits = inject(CreditService);

  protected readonly status = signal<TelegramLinkStatus | null>(null);
  protected readonly code = signal<TelegramLinkCode | null>(null);
  protected readonly error = signal('');

  ngOnInit() {
    this.refresh();
  }

  protected refresh() {
    this.credits.telegramLink().subscribe({
      next: status => {
        this.status.set(status);
        if (status.linked) this.code.set(null);
      },
      error: err => this.error.set(errorMessage(err))
    });
  }

  protected newCode() {
    this.error.set('');
    this.credits.telegramLinkCode().subscribe({
      next: code => this.code.set(code),
      error: err => this.error.set(errorMessage(err))
    });
  }

  protected unlink() {
    this.credits.telegramUnlink().subscribe({
      next: () => this.refresh(),
      error: err => this.error.set(errorMessage(err))
    });
  }
}
