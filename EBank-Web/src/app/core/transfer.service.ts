import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { config } from './config';
import { Transfer, TransferLimits } from './models';

export interface TransferRequest {
  sourceAccountId: string;
  destinationAccountId: string;
  amount: number;
  description: string | null;
}

@Injectable({ providedIn: 'root' })
export class TransferService {
  private readonly http = inject(HttpClient);
  private readonly url = `${config.apiUrl}/api/transfers`;

  send(request: TransferRequest, idempotencyKey: string) {
    return this.http.post<Transfer>(this.url, request, { headers: new HttpHeaders({ 'Idempotency-Key': idempotencyKey }) });
  }

  mine() {
    return this.http.get<Transfer[]>(`${this.url}/me`);
  }

  limits() {
    return this.http.get<TransferLimits>(`${this.url}/limits`);
  }

  all() {
    return this.http.get<Transfer[]>(this.url);
  }
}
