import { Component, inject, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { StatementService, monthLabel, previousMonth } from '../../services/statement.service';
import { StatementDetail, StatementJobResult, StatementSummary } from '../../models';
import { apiError } from '../../services/api-error';
import { StatementView } from '../../shared/statement-view';

/** Espace conseiller : lancement du job Spring Batch pour un mois et contrôle des relevés générés. */
@Component({
  selector: 'app-advisor-statements',
  imports: [CurrencyPipe, FormsModule, StatementView],
  templateUrl: './advisor-statements.html'
})
export class AdvisorStatements {
  private statements = inject(StatementService);

  month = previousMonth();
  list = signal<StatementSummary[]>([]);
  selected = signal<StatementDetail | null>(null);
  result = signal<StatementJobResult | null>(null);
  running = signal(false);
  loading = signal(false);
  error = signal('');
  label = monthLabel;

  constructor() {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set('');
    this.statements.all(this.month || undefined).subscribe({
      next: list => { this.list.set(list); this.loading.set(false); },
      error: err => { this.error.set(apiError(err, 'Impossible de charger les relevés.')); this.loading.set(false); }
    });
  }

  run(): void {
    if (!this.month) return;
    this.running.set(true);
    this.error.set('');
    this.result.set(null);
    this.statements.runJob(this.month).subscribe({
      next: result => { this.result.set(result); this.running.set(false); this.load(); },
      error: err => { this.error.set(apiError(err, 'Le job a échoué.')); this.running.set(false); }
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
