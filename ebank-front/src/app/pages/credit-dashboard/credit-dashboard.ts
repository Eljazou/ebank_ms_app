import { Component, computed, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { CreditService } from '../../services/credit.service';
import { CreditStats } from '../../models';
import { apiError } from '../../services/api-error';

/** Tableau de bord conseiller : compteurs par statut et délai moyen de décision, filtrés par période de dépôt. */
@Component({
  selector: 'app-credit-dashboard',
  imports: [DecimalPipe, FormsModule],
  templateUrl: './credit-dashboard.html',
  styleUrl: './credit-dashboard.css'
})
export class CreditDashboard {
  private credits = inject(CreditService);

  from = '';
  to = '';
  stats = signal<CreditStats | null>(null);
  error = signal('');

  delay = computed(() => {
    const hours = this.stats()?.averageDecisionHours;
    if (hours == null) return '—';
    if (hours < 1) return `${Math.round(hours * 60)} min`;
    if (hours < 48) return `${hours.toFixed(1)} h`;
    return `${(hours / 24).toFixed(1)} j`;
  });

  constructor() {
    this.load();
  }

  load(): void {
    this.error.set('');
    this.credits.stats({ from: this.from, to: this.to }).subscribe({
      next: s => this.stats.set(s),
      error: err => this.error.set(apiError(err, 'Impossible de charger les indicateurs.'))
    });
  }

  reset(): void {
    this.from = '';
    this.to = '';
    this.load();
  }

  percent(value: number): number {
    const total = this.stats()?.total ?? 0;
    return total ? (value / total) * 100 : 0;
  }
}
