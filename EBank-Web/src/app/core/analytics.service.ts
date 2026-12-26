import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { config } from './config';
import { accessToken } from './keycloak';
import { AccountStats, CreditStats, WindowStats } from './models';

@Injectable({ providedIn: 'root' })
export class AnalyticsService {
  private readonly http = inject(HttpClient);
  private readonly url = `${config.apiUrl}/api/analytics`;

  accounts() {
    return this.http.get<AccountStats[]>(`${this.url}/accounts`);
  }

  windows(from: Date) {
    return this.http.get<WindowStats[]>(`${this.url}/windows`, {
      params: new HttpParams().set('from', from.toISOString())
    });
  }

  creditStats(from: string, to: string) {
    let params = new HttpParams();
    if (from) params = params.set('from', from);
    if (to) params = params.set('to', to);
    return this.http.get<CreditStats>(`${this.url}/credits/stats`, { params });
  }

  live(onCreditChange: () => void = () => {}): Observable<AccountStats> {
    return new Observable<AccountStats>(subscriber => {
      let source: EventSource | undefined;
      let closed = false;
      const open = async () => {
        const token = await accessToken();
        if (closed) return;
        source = new EventSource(`${this.url}/stream?access_token=${encodeURIComponent(token)}`);
        source.addEventListener('account-stats', event =>
          subscriber.next(JSON.parse((event as MessageEvent).data)));
        source.addEventListener('credit-request', () => onCreditChange());
        source.onerror = () => {
          source?.close();
          if (!closed) setTimeout(open, 5000);
        };
      };
      open();
      return () => {
        closed = true;
        source?.close();
      };
    });
  }
}
