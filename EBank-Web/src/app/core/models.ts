export type CreditStatus = 'PENDING' | 'ACCEPTED' | 'REJECTED';
export type Channel = 'WEB' | 'TELEGRAM';

export interface CreditRequest {
  reference: string;
  customerId: number;
  amount: number;
  durationMonths: number;
  channel: Channel;
  status: CreditStatus;
  decisionReason: string | null;
  submittedAt: string;
  decidedAt: string | null;
}

export interface TelegramLinkCode {
  code: string;
  expiresAt: string;
}

export interface TelegramLinkStatus {
  linked: boolean;
  linkedAt: string | null;
}

export interface CreditStats {
  total: number;
  pending: number;
  accepted: number;
  rejected: number;
  averageDecisionDelaySeconds: number | null;
  web?: number;
  telegram?: number;
}

export interface AccountStats {
  accountId: string;
  customerId: number;
  currency: string;
  operationsCount: number;
  creditCount: number;
  debitCount: number;
  totalCredit: number;
  totalDebit: number;
}

export interface WindowStats {
  windowStart: string;
  windowEnd: string;
  stats: AccountStats;
}
