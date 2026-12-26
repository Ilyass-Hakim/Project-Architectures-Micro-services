import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { BankService } from './bank.service';
import { BankAccount, Customer } from './models';

@Injectable({ providedIn: 'root' })
export class Directory {
  private readonly bank = inject(BankService);
  private loading?: Promise<void>;

  readonly customers = signal<Customer[]>([]);
  readonly accounts = signal<BankAccount[]>([]);

  load(): Promise<void> {
    this.loading ??= this.fetch();
    return this.loading;
  }

  refresh(): Promise<void> {
    this.loading = this.fetch();
    return this.loading;
  }

  customer(id: number | undefined): Customer | undefined {
    return this.customers().find(customer => customer.id === id);
  }

  customerName(id: number | undefined): string {
    return this.customer(id)?.name ?? (id ? `Client n° ${id}` : '—');
  }

  account(id: string): BankAccount | undefined {
    return this.accounts().find(account => account.id === id);
  }

  private async fetch() {
    const [customers, accounts] = await Promise.all([
      firstValueFrom(this.bank.customers()).catch(() => this.customers()),
      firstValueFrom(this.bank.accounts()).catch(() => this.accounts())
    ]);
    this.customers.set(customers);
    this.accounts.set(accounts);
  }
}
