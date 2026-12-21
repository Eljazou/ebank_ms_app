import { Component, inject, signal } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { CreditService } from '../../services/credit.service';
import { CreditRequest } from '../../models';
import { apiError } from '../../services/api-error';
import { StatusBadge } from '../../shared/status-badge';

/** Espace client : toutes ses demandes, quel que soit le canal de dépôt. */
@Component({
  selector: 'app-my-credits',
  imports: [CurrencyPipe, DatePipe, RouterLink, StatusBadge],
  templateUrl: './my-credits.html'
})
export class MyCredits {
  private credits = inject(CreditService);

  requests = signal<CreditRequest[]>([]);
  loading = signal(true);
  error = signal('');

  constructor() {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.credits.mine().subscribe({
      next: list => { this.requests.set(list); this.loading.set(false); },
      error: err => { this.error.set(apiError(err, 'Impossible de charger vos demandes.')); this.loading.set(false); }
    });
  }
}
