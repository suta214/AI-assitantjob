import { APPLICATION_STATUS_LABELS } from '../../core/labels';
import { ApplicationListItem, ApplicationStatus } from '../../core/models';

export type KanbanGroupKey = 'TO_VALIDATE' | 'APPROVED' | 'SENT' | 'REPLIES' | 'CLOSED';

export interface KanbanGroup {
  key: KanbanGroupKey;
  label: string;
  statuses: readonly ApplicationStatus[];
}

/** Regroupement des statuts en colonnes Kanban. Chaque statut appartient à exactement une colonne. */
export const KANBAN_GROUPS: readonly KanbanGroup[] = [
  { key: 'TO_VALIDATE', label: 'À valider', statuses: ['DRAFT', 'PENDING_APPROVAL', 'GENERATING', 'SELECTED'] },
  { key: 'APPROVED', label: 'Approuvées', statuses: ['APPROVED', 'SENDING', 'TO_VERIFY'] },
  { key: 'SENT', label: 'Envoyées', statuses: ['SENT'] },
  { key: 'REPLIES', label: 'Réponses', statuses: ['REPLIED', 'INTERVIEW'] },
  { key: 'CLOSED', label: 'Clôturées', statuses: ['REJECTED', 'CLOSED', 'BLOCKED', 'EXPIRED', 'FAILED'] },
];

export interface KanbanColumn extends KanbanGroup {
  items: ApplicationListItem[];
}

export function groupKeyOf(status: ApplicationStatus): KanbanGroupKey {
  const group = KANBAN_GROUPS.find((g) => g.statuses.includes(status));
  // Statut inconnu (évolution future du contrat) : rangé dans « Clôturées » plutôt que perdu.
  return group?.key ?? 'CLOSED';
}

/**
 * Répartit les candidatures dans les colonnes Kanban, toujours dans l'ordre de KANBAN_GROUPS
 * (colonnes vides incluses). L'ordre relatif des éléments d'entrée est conservé.
 */
export function groupByKanban(items: readonly ApplicationListItem[]): KanbanColumn[] {
  const columns = KANBAN_GROUPS.map((g) => ({ ...g, items: [] as ApplicationListItem[] }));
  const byKey = new Map(columns.map((c) => [c.key, c]));
  for (const item of items) {
    byKey.get(groupKeyOf(item.status))!.items.push(item);
  }
  return columns;
}

export function statusLabel(s: ApplicationStatus): string {
  return APPLICATION_STATUS_LABELS[s] ?? s;
}
