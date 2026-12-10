import { Pipe, PipeTransform } from '@angular/core';

/**
 * Affiche une date dans un fuseau donné (ex. celui de la campagne), et non dans celui du navigateur :
 * « ven. 11 déc., 09:00 (Casablanca) ». Utilise les données de fuseaux du navigateur.
 */
export function formatInZone(iso: string | null | undefined, timeZone: string | null | undefined, long = false): string {
  if (!iso) return '—';
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return '—';
  const opts: Intl.DateTimeFormatOptions = {
    weekday: long ? 'long' : 'short', day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit',
  };
  try {
    const text = new Intl.DateTimeFormat('fr-FR', { ...opts, timeZone: timeZone || undefined }).format(date);
    const city = timeZone?.split('/').pop()?.replace(/_/g, ' ');
    return city ? `${text} (${city})` : text;
  } catch {
    return new Intl.DateTimeFormat('fr-FR', opts).format(date);
  }
}

@Pipe({ name: 'zonedDate' })
export class ZonedDatePipe implements PipeTransform {
  transform(iso: string | null | undefined, timeZone: string | null | undefined, long = false): string {
    return formatInZone(iso, timeZone, long);
  }
}
