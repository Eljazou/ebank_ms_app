import { Component, input, output } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { StatementDetail } from '../models';
import { monthLabel } from '../services/statement.service';

/** Détail d'un relevé : soldes, totaux et opérations du mois. */
@Component({
  selector: 'app-statement-view',
  imports: [CurrencyPipe, DatePipe],
  template: `
    @let s = statement().summary;
    <div class="card statement">
      <div class="statement-head">
        <div>
          <h2>Relevé de {{ label(s.period) }}</h2>
          <p class="muted">{{ s.customerName ?? 'Client ' + s.customerId }} · compte <span class="mono">{{ s.accountId }}</span>
            · {{ s.accountType === 'SAVING-ACCOUNT' ? 'Épargne' : 'Courant' }}</p>
        </div>
        <div class="statement-actions">
          <button class="btn btn-ghost" (click)="closed.emit()">Fermer</button>
          <button class="btn btn-primary" (click)="download.emit()">⤓ Télécharger le PDF</button>
        </div>
      </div>

      <div class="totals">
        <div><span class="t-label">Solde d'ouverture</span><span class="t-value">{{ s.openingBalance | currency: 'MAD' : 'symbol' : '1.2-2' }}</span></div>
        <div><span class="t-label">Total débits</span><span class="t-value debit">− {{ s.totalDebits | currency: 'MAD' : 'symbol' : '1.2-2' }}</span></div>
        <div><span class="t-label">Total crédits</span><span class="t-value credit">+ {{ s.totalCredits | currency: 'MAD' : 'symbol' : '1.2-2' }}</span></div>
        <div class="closing"><span class="t-label">Solde de clôture</span><span class="t-value">{{ s.closingBalance | currency: 'MAD' : 'symbol' : '1.2-2' }}</span></div>
      </div>

      <div class="table-wrap">
        <table>
          <thead><tr><th>Date</th><th>Libellé</th><th style="text-align:right">Débit</th><th style="text-align:right">Crédit</th></tr></thead>
          <tbody>
            @for (l of statement().lines; track l.operationId) {
              <tr>
                <td>{{ l.occurredAt | date: 'dd/MM/yyyy HH:mm' }}</td>
                <td>{{ l.description ?? '—' }}</td>
                <td class="amount debit" style="text-align:right">{{ l.type === 'DEBIT' ? (l.amount | currency: 'MAD' : 'symbol' : '1.2-2') : '' }}</td>
                <td class="amount credit" style="text-align:right">{{ l.type === 'CREDIT' ? (l.amount | currency: 'MAD' : 'symbol' : '1.2-2') : '' }}</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
      <p class="muted small">{{ s.operationCount }} opération(s) · généré le {{ s.generatedAt | date: 'dd/MM/yyyy HH:mm' }} par le job Spring Batch</p>
    </div>
  `,
  styles: `
    .statement { margin-top: 16px; display: flex; flex-direction: column; gap: 16px; }
    .statement-head { display: flex; justify-content: space-between; gap: 16px; align-items: flex-start; flex-wrap: wrap; }
    .statement-head h2, .statement-head p { margin: 0; }
    .statement-actions { display: flex; gap: 8px; }
    .totals { display: grid; grid-template-columns: repeat(auto-fit, minmax(160px, 1fr)); gap: 12px; }
    .totals > div { display: flex; flex-direction: column; gap: 4px; padding: 12px 14px; border-radius: 12px; background: #f8fafc; }
    .totals .closing { background: var(--primary); color: white; }
    .totals .closing .t-label { color: rgba(255, 255, 255, 0.8); }
    .t-label { font-size: 12px; color: var(--muted); font-weight: 500; }
    .t-value { font-size: 20px; font-weight: 700; }
    .debit { color: var(--danger); }
    .credit { color: var(--success); }
    .small { font-size: 12px; margin: 0; }
  `
})
export class StatementView {
  statement = input.required<StatementDetail>();
  closed = output<void>();
  download = output<void>();
  label = monthLabel;
}
