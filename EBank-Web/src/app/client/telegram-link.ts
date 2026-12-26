import { Component, OnDestroy, OnInit, computed, inject, signal, viewChild } from '@angular/core';
import { ClientSession } from '../core/client-session';
import { CreditService } from '../core/credit.service';
import { clock, errorMessage, longDate } from '../core/format';
import { TelegramLinkCode } from '../core/models';
import { Icon } from '../shared/icon';
import { Modal } from '../shared/modal';
import { PageTitle } from '../shared/page-title';

@Component({
  selector: 'app-telegram-link',
  imports: [Icon, Modal, PageTitle],
  template: `
    <app-page-title heading="Assistant Telegram" sub="Accédez à vos services E-Bank depuis Telegram." />
    <div class="stack">
      @if (message()) { <p class="success" role="status">{{ message() }}</p> }
      <div class="split">
        <section class="panel">
          <div class="between head"><h2>Liaison Telegram</h2><span class="icon blue"><svg i="send" [size]="22"></svg></span></div>
          <div class="stack">
            @if (linked()) {
              <div class="line"><span class="badge live">Lié</span><span class="sub">Depuis le {{ full(session.telegram()!.linkedAt!) }}</span></div>
            } @else {
              <span class="badge neutral">Non lié</span>
            }
            @if (linked() && !relink()) {
              <div class="line">
                <button type="button" class="primary" (click)="relink.set(true); message.set('')"><svg i="send" [size]="17"></svg>Lier un autre compte Telegram</button>
                <button type="button" class="btn neg" (click)="unlinkModal().show()">Délier</button>
              </div>
            } @else {
              <div>
                <ol>
                  <li>Générez un code de liaison.</li>
                  <li>Envoyez <b>/lier {{ code()?.code ?? 'CODE' }}</b> au bot E-Bank dans Telegram.</li>
                  <li>Revenez ici et confirmez l’envoi du code.</li>
                </ol>
                @if (code(); as current) {
                  <div class="note">
                    <div class="code"><b>{{ current.code }}</b></div>
                    <p>{{ expired() ? 'Code expiré. Générez un nouveau code.' : 'Expire à ' + time(current.expiresAt) + ' · Valable 10 minutes, à usage unique.' }}</p>
                  </div>
                  <br>
                  <div class="line">
                    <button type="button" class="primary" [disabled]="expired()" (click)="confirmSent()"><svg i="check" [size]="17"></svg>J’ai envoyé le code</button>
                    <button type="button" class="btn" (click)="generate()">Nouveau code</button>
                  </div>
                } @else {
                  <button type="button" class="primary" (click)="generate()"><svg i="send" [size]="17"></svg>Générer un code de liaison</button>
                }
                @if (relink()) { <br><button type="button" class="lite" (click)="relink.set(false); code.set(null)">Annuler</button> }
              </div>
            }
            @if (error()) { <p class="error" role="alert">{{ error() }}</p> }
          </div>
        </section>
        <section class="panel">
          <div class="between head"><h2>À demander au bot</h2></div>
          <div class="stack compact">
            @for (example of examples; track example) { <p class="example">« {{ example }} »</p> }
            <p class="note">Une demande de crédit sur Telegram est créée uniquement après un clic sur <b>Confirmer</b>.</p>
          </div>
        </section>
      </div>
    </div>

    <app-modal #unlink title="Délier Telegram">
      <div class="stack">
        <p>Le bot E-Bank ne pourra plus accéder à vos demandes ni à vos relevés.</p>
        <div class="line">
          <button type="button" class="danger" (click)="unlinkConfirmed()">Délier</button>
          <button type="button" class="btn" (click)="unlinkModal().close()">Annuler</button>
        </div>
      </div>
    </app-modal>
  `
})
export class TelegramLink implements OnInit, OnDestroy {
  protected readonly session = inject(ClientSession);
  private readonly credits = inject(CreditService);
  protected readonly unlinkModal = viewChild.required<Modal>('unlink');

  protected readonly examples = ['Je veux un crédit de 50 000 MAD sur 24 mois', 'Où en sont mes demandes ?', 'Donne-moi mon relevé de décembre 2026'];
  protected readonly code = signal<TelegramLinkCode | null>(null);
  protected readonly relink = signal(false);
  protected readonly message = signal('');
  protected readonly error = signal('');
  private readonly now = signal(Date.now());
  private timer?: ReturnType<typeof setInterval>;

  protected readonly linked = computed(() => !!this.session.telegram()?.linked);
  protected readonly expired = computed(() => !!this.code() && new Date(this.code()!.expiresAt).getTime() <= this.now());
  protected readonly full = longDate;
  protected readonly time = clock;

  ngOnInit() {
    this.session.refreshTelegram();
    this.timer = setInterval(() => this.now.set(Date.now()), 1000);
  }

  ngOnDestroy() {
    clearInterval(this.timer);
  }

  protected generate() {
    this.error.set('');
    this.message.set('');
    this.credits.telegramLinkCode().subscribe({
      next: code => this.code.set(code),
      error: err => this.error.set(errorMessage(err))
    });
  }

  protected confirmSent() {
    const before = this.session.telegram()?.linkedAt;
    this.credits.telegramLink().subscribe({
      next: status => {
        if (status.linked && status.linkedAt !== before) {
          this.session.telegram.set(status);
          this.code.set(null);
          this.relink.set(false);
          this.error.set('');
          this.message.set('Le compte Telegram a été lié avec succès.');
        } else {
          this.error.set('Le bot n’a pas encore reçu ce code. Envoyez /lier suivi du code dans Telegram, puis réessayez.');
        }
      },
      error: err => this.error.set(errorMessage(err))
    });
  }

  protected unlinkConfirmed() {
    this.credits.telegramUnlink().subscribe({
      next: () => {
        this.unlinkModal().close();
        this.code.set(null);
        this.session.refreshTelegram();
        this.message.set('Le compte Telegram a été délié.');
      },
      error: err => this.error.set(errorMessage(err))
    });
  }
}
