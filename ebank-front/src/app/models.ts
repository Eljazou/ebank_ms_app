export interface Customer {
  id: number;
  name: string;
  email: string;
}

export interface BankAccount {
  id: string;
  createdAt: string;
  balance: number;
  type: 'CURRENT-ACCOUNT' | 'SAVING-ACCOUNT' | string;
  customerId: number;
  customer?: Customer | null;
}

export interface ChatMessage {
  from: 'user' | 'bot';
  text: string;
}

export type CreditStatus = 'EN_ATTENTE' | 'ACCEPTEE' | 'REFUSEE';
export type CreditChannel = 'ANGULAR' | 'TELEGRAM';

export interface CreditRequest {
  reference: string;
  amount: number;
  durationMonths: number;
  status: CreditStatus;
  statusLabel: string;
  channel: CreditChannel;
  ownerUsername: string;
  ownerName: string;
  createdAt: string;
  decidedAt: string | null;
  decisionReason: string | null;
  decidedBy: string | null;
}

export interface CreditStats {
  pending: number;
  accepted: number;
  refused: number;
  total: number;
  averageDecisionHours: number | null;
  byChannel: Record<CreditChannel, number>;
}

export interface TelegramLinkStatus {
  linked: boolean;
  chatId: string | null;
  linkedAt: string | null;
}

export interface LinkCode {
  code: string;
  expiresAt: string;
}

export interface StatementSummary {
  id: number;
  accountId: string;
  accountType: string;
  period: string;
  customerId: number;
  customerName: string | null;
  openingBalance: number;
  closingBalance: number;
  totalDebits: number;
  totalCredits: number;
  operationCount: number;
  generatedAt: string;
}

export interface StatementLine {
  operationId: string;
  occurredAt: string;
  type: 'DEBIT' | 'CREDIT';
  amount: number;
  description: string | null;
}

export interface StatementDetail {
  summary: StatementSummary;
  lines: StatementLine[];
}

export interface StatementJobResult {
  executionId: number;
  month: string;
  status: string;
  accountsRead: number;
  statementsWritten: number;
  created: number;
  updated: number;
  totalForMonth: number;
}
