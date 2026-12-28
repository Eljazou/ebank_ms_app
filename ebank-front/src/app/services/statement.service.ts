import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { StatementDetail, StatementJobResult, StatementSummary } from '../models';

/** Appels du statement-service via le gateway (proxy : /api/statements -> /STATEMENT-SERVICE/statements). */
@Injectable({ providedIn: 'root' })
export class StatementService {
  private http = inject(HttpClient);

  mine(): Observable<StatementSummary[]> {
    return this.http.get<StatementSummary[]>('/api/statements/mine');
  }

  all(month?: string): Observable<StatementSummary[]> {
    const params = month ? new HttpParams().set('month', month) : undefined;
    return this.http.get<StatementSummary[]>('/api/statements', { params });
  }

  get(id: number): Observable<StatementDetail> {
    return this.http.get<StatementDetail>(`/api/statements/${id}`);
  }

  /** Le PDF passe par HttpClient pour que le jeton Keycloak soit envoyé. */
  pdf(id: number): Observable<Blob> {
    return this.http.get(`/api/statements/${id}/pdf`, { responseType: 'blob' });
  }

  runJob(month: string): Observable<StatementJobResult> {
    return this.http.post<StatementJobResult>('/api/statements/jobs', {}, { params: new HttpParams().set('month', month) });
  }

  download(statement: StatementSummary, onError: (err: unknown) => void): void {
    this.pdf(statement.id).subscribe({
      next: blob => {
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.download = `releve-${statement.period}-${statement.accountId.slice(0, 8)}.pdf`;
        link.click();
        URL.revokeObjectURL(url);
      },
      error: onError
    });
  }
}

/** « 2026-11 » -> « novembre 2026 ». */
export function monthLabel(period: string): string {
  const [year, month] = period.split('-').map(Number);
  return new Date(year, month - 1, 1).toLocaleDateString('fr-FR', { month: 'long', year: 'numeric' });
}

/** Mois précédent au format AAAA-MM. */
export function previousMonth(): string {
  const d = new Date();
  d.setDate(1);
  d.setMonth(d.getMonth() - 1);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`;
}
