export type CreditStatus = 'PENDING' | 'ACCEPTED' | 'REJECTED';
export type Channel = 'WEB' | 'TELEGRAM';
export type AccountType = 'CURRENT_ACCOUNT' | 'SAVING_ACCOUNT';
export type OperationType = 'CREDIT' | 'DEBIT';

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

export interface Customer {
  id: number;
  name: string;
  email: string;
}

export interface BankAccount {
  id: string;
  createdAt: string;
  balance: number;
  currency: string;
  type: AccountType;
  customerId: number;
  customer?: Customer | null;
}

export interface Operation {
  id: number;
  accountId: string;
  type: OperationType;
  amount: number;
  balanceAfter: number;
  description: string | null;
  operationDate: string;
}

export interface StatementLine {
  operationDate: string;
  type: OperationType;
  amount: number;
  balanceAfter: number;
  description: string | null;
}

export interface Statement {
  id: number;
  accountId: string;
  customerId: number;
  period: string;
  currency: string;
  openingBalance: number;
  closingBalance: number;
  totalCredit: number;
  totalDebit: number;
  operationsCount: number;
  generatedAt: string;
  lines: StatementLine[];
}

export interface GenerationResult {
  period: string;
  status: string;
  statements: number;
}

export type TransferDirection = 'SENT' | 'RECEIVED' | 'INTERNAL';

export interface Transfer {
  reference: string;
  sourceAccountId: string;
  destinationAccountId: string;
  amount: number;
  currency: string;
  description: string | null;
  direction: TransferDirection;
  createdAt: string;
}

export interface TransferLimits {
  maxAmount: number;
  dailyLimit: number;
  sentToday: number;
}
