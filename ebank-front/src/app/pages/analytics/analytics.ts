import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { CurrencyPipe, DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { forkJoin } from 'rxjs';
import { AuthService } from '../../auth/auth.service';

interface WindowIndicators {
  windowStart: string;
  windowEnd: string;
  count: number;
  totalDebit: number;
  totalCredit: number;
  net: number;
}

interface AccountIndicators {
  accountId: string;
  count: number;
  totalDebit: number;
  totalCredit: number;
  net: number;
  latestWindow: WindowIndicators | null;
}

interface Summary {
  accounts: number;
  operations: number;
  totalDebit: number;
  totalCredit: number;
  net: number;
}

interface Snapshot {
  summary: Summary;
  accounts: AccountIndicators[];
}

type Mode = 'connecting' | 'live' | 'polling';

const API = '/api/analytics';
const SIMULATE_URL = '/api/operations/simulate?count=10';
const POLL_INTERVAL_MS = 5000;

@Component({
  selector: 'app-analytics',
  imports: [CurrencyPipe, DatePipe, DecimalPipe],
  templateUrl: './analytics.html',
  styleUrl: './analytics.css'
})
export class Analytics {
  private http = inject(HttpClient);
  private auth = inject(AuthService);
  private streamAbort = new AbortController();
  private pollTimer?: ReturnType<typeof setInterval>;

  summary = signal<Summary | null>(null);
  accounts = signal<AccountIndicators[]>([]);
  mode = signal<Mode>('connecting');
  updatedAt = signal<Date | null>(null);
  error = signal('');
  notice = signal('');
  generating = signal(false);

  debitPercent = computed(() => {
    const s = this.summary();
    const volume = s ? s.totalDebit + s.totalCredit : 0;
    return volume ? Math.round((s!.totalDebit / volume) * 100) : 0;
  });

  constructor() {
    inject(DestroyRef).onDestroy(() => {
      this.streamAbort.abort();
      clearInterval(this.pollTimer);
    });
    this.load();
    this.listen();
  }

  generate(): void {
    this.generating.set(true);
    this.notice.set('');
    this.http.post<unknown[]>(SIMULATE_URL, null).subscribe({
      next: ops => {
        this.notice.set(`${ops.length} opérations enregistrées, les indicateurs se mettent à jour…`);
        this.generating.set(false);
        if (this.mode() === 'polling') this.load();
      },
      error: () => {
        this.error.set("La génération d'opérations a échoué. Vérifie que ebank-service est démarré.");
        this.generating.set(false);
      }
    });
  }

  shortId(id: string): string {
    return id.length > 8 ? `${id.slice(0, 8)}…` : id;
  }

  private load(): void {
    forkJoin({
      summary: this.http.get<Summary>(`${API}/summary`),
      accounts: this.http.get<AccountIndicators[]>(`${API}/accounts`)
    }).subscribe({
      next: snapshot => this.apply(snapshot),
      error: () => this.error.set(
        "Impossible de joindre analytics-service. Vérifie qu'il est démarré (8060) ainsi que Kafka et le gateway.")
    });
  }

  private apply(snapshot: Snapshot): void {
    this.summary.set(snapshot.summary);
    this.accounts.set(snapshot.accounts);
    this.updatedAt.set(new Date());
    this.error.set('');
  }

  /** Server-Sent Events over fetch(), because EventSource cannot send the Authorization header. */
  private async listen(): Promise<void> {
    try {
      const token = await this.auth.getToken();
      const response = await fetch(`${API}/stream`, {
        headers: { Authorization: `Bearer ${token}`, Accept: 'text/event-stream' },
        signal: this.streamAbort.signal
      });
      if (!response.ok || !response.body) throw new Error(`HTTP ${response.status}`);
      this.mode.set('live');
      await this.readEvents(response.body);
    } catch {
      // network error, refused token or proxy without streaming: fall back below
    }
    if (!this.streamAbort.signal.aborted) this.startPolling();
  }

  private async readEvents(body: ReadableStream<Uint8Array>): Promise<void> {
    const reader = body.getReader();
    const decoder = new TextDecoder();
    let buffer = '';
    for (;;) {
      const { value, done } = await reader.read();
      if (done) return;
      buffer += decoder.decode(value, { stream: true });
      const events = buffer.split(/\r?\n\r?\n/);
      buffer = events.pop() ?? '';
      events.forEach(event => this.handleEvent(event));
    }
  }

  private handleEvent(event: string): void {
    const data = event
      .split(/\r?\n/)
      .filter(line => line.startsWith('data:'))
      .map(line => line.slice(5).trimStart())
      .join('\n');
    if (data) this.apply(JSON.parse(data) as Snapshot);
  }

  private startPolling(): void {
    this.mode.set('polling');
    this.pollTimer = setInterval(() => this.load(), POLL_INTERVAL_MS);
  }
}
