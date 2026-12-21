import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { config } from './config';
import { CreditRequest, CreditStats, CreditStatus } from './models';

@Injectable({ providedIn: 'root' })
export class CreditService {
  private readonly http = inject(HttpClient);
  private readonly url = `${config.apiUrl}/api/credits`;

  submit(amount: number, durationMonths: number) {
    return this.http.post<CreditRequest>(this.url, { amount, durationMonths });
  }

  mine() {
    return this.http.get<CreditRequest[]>(`${this.url}/me`);
  }

  search(status: CreditStatus | '', from: string, to: string) {
    return this.http.get<CreditRequest[]>(this.url, { params: period(from, to, status ? { status } : {}) });
  }

  stats(from: string, to: string) {
    return this.http.get<CreditStats>(`${this.url}/stats`, { params: period(from, to) });
  }

  decide(reference: string, decision: 'ACCEPTED' | 'REJECTED', reason: string) {
    return this.http.post<CreditRequest>(`${this.url}/${reference}/decision`, { decision, reason });
  }
}

function period(from: string, to: string, extra: Record<string, string> = {}): HttpParams {
  let params = new HttpParams({ fromObject: extra });
  if (from) params = params.set('from', from);
  if (to) params = params.set('to', to);
  return params;
}
