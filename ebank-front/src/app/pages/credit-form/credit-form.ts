import { Component, inject, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { CreditService } from '../../services/credit.service';
import { CreditRequest } from '../../models';
import { apiError } from '../../services/api-error';

type Step = 'form' | 'confirm' | 'done';

/** Dépôt d'une demande : saisie, récapitulatif à confirmer, puis affichage de la référence. */
@Component({
  selector: 'app-credit-form',
  imports: [FormsModule, CurrencyPipe, RouterLink],
  templateUrl: './credit-form.html',
  styleUrl: './credit-form.css'
})
export class CreditForm {
  private credits = inject(CreditService);

  readonly minAmount = 1000;
  readonly maxAmount = 1000000;
  readonly minDuration = 6;
  readonly maxDuration = 360;

  amount: number | null = null;
  durationMonths: number | null = null;
  step = signal<Step>('form');
  sending = signal(false);
  error = signal('');
  created = signal<CreditRequest | null>(null);

  valid(): boolean {
    const a = this.amount, d = this.durationMonths;
    return a != null && d != null && a >= this.minAmount && a <= this.maxAmount
      && Number.isInteger(d) && d >= this.minDuration && d <= this.maxDuration;
  }

  review(): void {
    this.error.set('');
    if (this.valid()) this.step.set('confirm');
  }

  confirm(): void {
    if (!this.valid() || this.sending()) return;
    this.sending.set(true);
    this.credits.submit(this.amount!, this.durationMonths!).subscribe({
      next: request => {
        this.created.set(request);
        this.step.set('done');
        this.sending.set(false);
      },
      error: err => {
        this.error.set(apiError(err, 'La demande n\'a pas pu être enregistrée.'));
        this.step.set('form');
        this.sending.set(false);
      }
    });
  }

  restart(): void {
    this.amount = null;
    this.durationMonths = null;
    this.created.set(null);
    this.step.set('form');
  }
}
