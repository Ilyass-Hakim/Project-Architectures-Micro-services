import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { config } from './config';
import { GenerationResult, Statement } from './models';

@Injectable({ providedIn: 'root' })
export class StatementService {
  private readonly http = inject(HttpClient);
  private readonly url = `${config.apiUrl}/api/statements`;

  mine() {
    return this.http.get<Statement[]>(`${this.url}/me`);
  }

  all(period = '') {
    return this.http.get<Statement[]>(this.url, { params: period ? new HttpParams().set('period', period) : {} });
  }

  ofCustomer(customerId: number) {
    return this.http.get<Statement[]>(`${this.url}/customer/${customerId}`);
  }

  byId(id: number) {
    return this.http.get<Statement>(`${this.url}/${id}`);
  }

  pdf(id: number) {
    return this.http.get(`${this.url}/${id}/pdf`, { responseType: 'blob', observe: 'response' });
  }

  generate(period: string) {
    return this.http.post<GenerationResult>(`${this.url}/generate`, null, { params: new HttpParams().set('period', period) });
  }
}
