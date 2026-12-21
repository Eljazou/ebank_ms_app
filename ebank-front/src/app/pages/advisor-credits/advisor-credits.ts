import { Component, inject, signal } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { CreditService } from '../../services/credit.service';
import { CreditRequest, CreditStatus } from '../../models';
import { apiError } from '../../services/api-error';
import { StatusBadge } from '../../shared/status-badge';

/** Espace conseiller : toutes les demandes, filtrées, et leur traitement avec un motif obligatoire. */
@Component({
  selector: 'app-advisor-credits',
  imports: [CurrencyPipe, DatePipe, FormsModule, StatusBadge],
  templateUrl: './advisor-credits.html',
  styleUrl: './advisor-credits.css'
})
export class AdvisorCredits {
  private credits = inject(CreditService);

  status: CreditStatus | '' = 'EN_ATTENTE';
  from = '';
  to = '';
  requests = signal<CreditRequest[]>([]);
  loading = signal(true);
  error = signal('');
  success = signal('');
  selected = signal<CreditRequest | null>(null);
  reason = '';
  deciding = signal(false);

  constructor() {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.credits.search({ status: this.status, from: this.from, to: this.to }).subscribe({
      next: list => { this.requests.set(list); this.loading.set(false); },
      error: err => { this.error.set(apiError(err, 'Impossible de charger les demandes.')); this.loading.set(false); }
    });
  }

  open(request: CreditRequest): void {
    this.selected.set(request);
    this.reason = '';
    this.error.set('');
    this.success.set('');
  }

  decide(decision: 'accept' | 'refuse'): void {
    const request = this.selected();
    if (!request || !this.reason.trim() || this.deciding()) return;
    this.deciding.set(true);
    this.credits.decide(request.reference, decision, this.reason.trim()).subscribe({
      next: updated => {
        this.success.set(`Demande ${updated.reference} : ${updated.statusLabel}.`);
        this.selected.set(null);
        this.deciding.set(false);
        this.load();
      },
      error: err => {
        this.error.set(apiError(err, 'La décision n\'a pas été enregistrée.'));
        this.deciding.set(false);
        this.load();
      }
    });
  }
}
