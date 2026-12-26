import { AccountType } from './models';

const amountFormat = new Intl.NumberFormat('fr-FR', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const statusLabels = { PENDING: 'En attente', ACCEPTED: 'Acceptée', REJECTED: 'Refusée' } as const;
const statusClasses = { PENDING: 'pending', ACCEPTED: '', REJECTED: 'refused' } as const;

export type Status = keyof typeof statusLabels;

export function amount(value: number): string {
  return amountFormat.format(value).replace(/\u202f/g, '\u00a0');
}

export function asDate(value: string | Date): Date {
  if (value instanceof Date) return value;
  if (value.length === 7) return new Date(`${value}-01T12:00`);
  if (value.length === 10) return new Date(`${value}T12:00`);
  return new Date(value);
}

export function shortDate(value: string | Date, options: Intl.DateTimeFormatOptions = { day: 'numeric', month: 'short', year: 'numeric' }): string {
  return asDate(value).toLocaleDateString('fr-FR', options);
}

export function longDate(value: string | Date): string {
  return shortDate(value, { day: 'numeric', month: 'long', year: 'numeric' });
}

export function clock(value: string | Date): string {
  return asDate(value).toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' });
}

export function capitalize(text: string): string {
  return text ? text[0].toUpperCase() + text.slice(1) : text;
}

export function monthLabel(period: string): string {
  return capitalize(shortDate(period, { month: 'long', year: 'numeric' }));
}

export function todayLabel(): string {
  return capitalize(shortDate(new Date(), { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' }));
}

export function pad(value: number): string {
  return String(value).padStart(2, '0');
}

export function dayKey(date: Date): string {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

export function monthKey(offset = 0, from = new Date()): string {
  return dayKey(new Date(from.getFullYear(), from.getMonth() + offset, 1)).slice(0, 7);
}

export function statusLabel(status: Status): string {
  return statusLabels[status];
}

export function statusClass(status: Status): string {
  return statusClasses[status];
}

export function accountTypeLabel(type: AccountType | undefined): string {
  return type === 'SAVING_ACCOUNT' ? 'Compte épargne' : 'Compte courant';
}

export function shortId(id: string): string {
  const compact = id.replace(/-/g, '').toUpperCase();
  return `${compact.slice(0, 4)} ${compact.slice(4, 8)}`;
}

export function signed(operation: { type: string; amount: number }): number {
  return operation.type === 'DEBIT' ? -operation.amount : operation.amount;
}

export function operationLabel(operation: { type: string; description: string | null }): string {
  return operation.description?.trim() || (operation.type === 'CREDIT' ? 'Opération au crédit' : 'Opération au débit');
}

export function delayLabel(seconds: number | null | undefined): string {
  if (seconds === null || seconds === undefined) return '—';
  const minutes = Math.round(seconds / 60);
  if (minutes < 60) return `${minutes} min`;
  return `${Math.floor(minutes / 60)} h ${pad(minutes % 60)}`;
}

export function initials(name: string): string {
  return name.split(/\s+/).filter(Boolean).slice(0, 2).map(part => part[0].toUpperCase()).join('') || '?';
}

export function errorMessage(error: unknown, fallback = 'Le service est indisponible pour le moment. Réessayez plus tard.'): string {
  const body = (error as { error?: { detail?: string } })?.error;
  return body?.detail ?? fallback;
}
