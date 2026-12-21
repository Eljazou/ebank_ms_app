import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { CreditRequest, CreditStats, CreditStatus, LinkCode, TelegramLinkStatus } from '../models';

/** Appels du credit-service via le gateway (proxy : /api/credits, /api/telegram -> /CREDIT-SERVICE). */
@Injectable({ providedIn: 'root' })
export class CreditService {
  private http = inject(HttpClient);

  submit(amount: number, durationMonths: number): Observable<CreditRequest> {
    return this.http.post<CreditRequest>('/api/credits', { amount, durationMonths });
  }

  mine(): Observable<CreditRequest[]> {
    return this.http.get<CreditRequest[]>('/api/credits/mine');
  }

  search(filter: { status?: CreditStatus | ''; from?: string; to?: string }): Observable<CreditRequest[]> {
    return this.http.get<CreditRequest[]>('/api/credits', { params: this.params(filter) });
  }

  decide(reference: string, decision: 'accept' | 'refuse', reason: string): Observable<CreditRequest> {
    return this.http.post<CreditRequest>(`/api/credits/${encodeURIComponent(reference)}/${decision}`, { reason });
  }

  stats(period: { from?: string; to?: string }): Observable<CreditStats> {
    return this.http.get<CreditStats>('/api/credits/stats', { params: this.params(period) });
  }

  telegramStatus(): Observable<TelegramLinkStatus> {
    return this.http.get<TelegramLinkStatus>('/api/telegram/link');
  }

  createLinkCode(): Observable<LinkCode> {
    return this.http.post<LinkCode>('/api/telegram/link-code', {});
  }

  unlinkTelegram(): Observable<void> {
    return this.http.delete<void>('/api/telegram/link');
  }

  private params(values: Record<string, string | undefined>): HttpParams {
    let params = new HttpParams();
    for (const [key, value] of Object.entries(values)) {
      if (value) params = params.set(key, value);
    }
    return params;
  }
}
