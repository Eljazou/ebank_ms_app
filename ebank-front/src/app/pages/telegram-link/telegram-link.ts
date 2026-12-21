import { Component, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { CreditService } from '../../services/credit.service';
import { LinkCode, TelegramLinkStatus } from '../../models';
import { apiError } from '../../services/api-error';
import { BOT_LINKS } from '../../bots.config';

/**
 * Lier Telegram : un code à usage unique est généré dans cette session authentifiée,
 * puis envoyé au bot ("/lier CODE"). Le bot n'a jamais à connaître l'identité du client.
 */
@Component({
  selector: 'app-telegram-link',
  imports: [DatePipe],
  templateUrl: './telegram-link.html',
  styleUrl: './telegram-link.css'
})
export class TelegramLink {
  private credits = inject(CreditService);

  readonly botUrl = BOT_LINKS.telegram;
  status = signal<TelegramLinkStatus | null>(null);
  code = signal<LinkCode | null>(null);
  error = signal('');

  constructor() {
    this.refresh();
  }

  refresh(): void {
    this.credits.telegramStatus().subscribe({
      next: s => {
        this.status.set(s);
        if (s.linked) this.code.set(null);
      },
      error: err => this.error.set(apiError(err, 'Impossible de lire l\'état du lien Telegram.'))
    });
  }

  generate(): void {
    this.error.set('');
    this.credits.createLinkCode().subscribe({
      next: c => this.code.set(c),
      error: err => this.error.set(apiError(err, 'Impossible de générer un code.'))
    });
  }

  unlink(): void {
    this.credits.unlinkTelegram().subscribe({
      next: () => this.refresh(),
      error: err => this.error.set(apiError(err, 'Impossible de supprimer le lien.'))
    });
  }
}
