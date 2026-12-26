import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom, forkJoin } from 'rxjs';
import { BankService } from './bank.service';
import { CreditService } from './credit.service';
import { keycloak } from './keycloak';
import { BankAccount, Customer, Operation, TelegramLinkStatus } from './models';

@Injectable({ providedIn: 'root' })
export class ClientSession {
  private readonly bank = inject(BankService);
  private readonly credits = inject(CreditService);
  private loading?: Promise<void>;

  readonly customer = signal<Customer | null>(null);
  readonly accounts = signal<BankAccount[]>([]);
  readonly operations = signal<Operation[]>([]);
  readonly telegram = signal<TelegramLinkStatus | null>(null);
  readonly ready = signal(false);
  readonly error = signal('');

  load(): Promise<void> {
    this.loading ??= this.fetch();
    return this.loading;
  }

  refresh(): Promise<void> {
    this.loading = this.fetch();
    return this.loading;
  }

  account(id: string): BankAccount | undefined {
    return this.accounts().find(account => account.id === id);
  }

  refreshTelegram() {
    this.credits.telegramLink().subscribe({ next: status => this.telegram.set(status), error: () => this.telegram.set(null) });
  }

  private async fetch() {
    const email = (keycloak.tokenParsed?.['email'] as string) ?? '';
    this.refreshTelegram();
    try {
      const customer = await firstValueFrom(this.bank.customerByEmail(email));
      this.customer.set(customer);
      const accounts = await firstValueFrom(this.bank.accountsOf(customer.id));
      this.accounts.set(accounts);
      const lists = accounts.length ? await firstValueFrom(forkJoin(accounts.map(account => this.bank.operations(account.id)))) : [];
      this.operations.set(lists.flat().sort((a, b) => b.operationDate.localeCompare(a.operationDate)));
      this.error.set('');
    } catch {
      this.error.set('Impossible de charger vos comptes pour le moment.');
    } finally {
      this.ready.set(true);
    }
  }
}
