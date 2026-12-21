const statusLabels = { PENDING: 'En attente', ACCEPTED: 'Acceptée', REJECTED: 'Refusée' } as const;

export function statusLabel(status: keyof typeof statusLabels): string {
  return statusLabels[status];
}

export function delayLabel(seconds: number | null): string {
  if (seconds === null) return '—';
  if (seconds < 60) return `${seconds} s`;
  const minutes = Math.round(seconds / 60);
  if (minutes < 60) return `${minutes} min`;
  const hours = Math.round(minutes / 6) / 10;
  if (hours < 48) return `${hours} h`;
  return `${Math.round(hours / 2.4) / 10} j`;
}

export function errorMessage(error: unknown): string {
  const body = (error as { error?: { detail?: string } })?.error;
  return body?.detail ?? "Une erreur est survenue, réessayez.";
}
