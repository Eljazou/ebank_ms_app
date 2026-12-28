import { Component, inject, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { StatementService, monthLabel } from '../../services/statement.service';
import { StatementDetail, StatementSummary } from '../../models';
import { apiError } from '../../services/api-error';
import { StatementView } from '../../shared/statement-view';

/** Espace client : relevés mensuels de ses propres comptes, consultables et téléchargeables. */
@Component({
  selector: 'app-my-statements',
  imports: [CurrencyPipe, StatementView],
  templateUrl: './my-statements.html'
})
export class MyStatements {
  private statements = inject(StatementService);

  list = signal<StatementSummary[]>([]);
  selected = signal<StatementDetail | null>(null);
  loading = signal(true);
  error = signal('');
  label = monthLabel;

  constructor() {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set('');
    this.statements.mine().subscribe({
      next: list => { this.list.set(list); this.loading.set(false); },
      error: err => { this.error.set(apiError(err, 'Impossible de charger vos relevés.')); this.loading.set(false); }
    });
  }

  open(s: StatementSummary): void {
    this.statements.get(s.id).subscribe({
      next: detail => this.selected.set(detail),
      error: err => this.error.set(apiError(err, 'Impossible d\'ouvrir ce relevé.'))
    });
  }

  download(s: StatementSummary): void {
    this.statements.download(s, err => this.error.set(apiError(err, 'Téléchargement impossible.')));
  }
}
