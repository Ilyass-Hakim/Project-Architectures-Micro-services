import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { config } from './config';
import { BankAccount, Customer, Operation, OperationType } from './models';

@Injectable({ providedIn: 'root' })
export class BankService {
  private readonly http = inject(HttpClient);
  private readonly url = `${config.apiUrl}/api`;

  customers() {
    return this.http.get<Customer[]>(`${this.url}/customers`);
  }

  customerByEmail(email: string) {
    return this.http.get<Customer>(`${this.url}/customers/by-email`, { params: new HttpParams().set('email', email) });
  }

  accounts() {
    return this.http.get<BankAccount[]>(`${this.url}/bankAccounts`);
  }

  account(id: string) {
    return this.http.get<BankAccount>(`${this.url}/bankAccounts/${id}`);
  }

  accountsOf(customerId: number) {
    return this.http.get<BankAccount[]>(`${this.url}/bankAccounts/customer/${customerId}`);
  }

  operations(accountId: string) {
    return this.http.get<Operation[]>(`${this.url}/bankAccounts/${accountId}/operations`);
  }

  addOperation(accountId: string, type: OperationType, amount: number, description: string) {
    return this.http.post<Operation>(`${this.url}/bankAccounts/${accountId}/operations`, { type, amount, description });
  }
}
