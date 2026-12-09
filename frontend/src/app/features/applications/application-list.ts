import { DatePipe } from '@angular/common';
import { Component, computed, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ApplicationsService } from '../../core/api/applications.service';
import { ALL_APPLICATION_STATUSES, APPLICATION_STATUS_LABELS, countryName } from '../../core/labels';
import { ApplicationListItem, ApplicationStatus, Page } from '../../core/models';
import { Pager } from '../../shared/pager';
import { ScoreBadge } from '../../shared/score-badge';
import { StatusBadge } from '../../shared/status-badge';
import { groupByKanban, KANBAN_GROUPS, KanbanGroupKey } from './kanban';

type ViewMode = 'table' | 'kanban';

/** Convertit la valeur du filtre (`group:CLE`, `status:STATUT` ou vide) en liste de statuts. */
export function statusesForFilter(filter: string): ApplicationStatus[] {
  if (filter.startsWith('group:')) {
    const key = filter.slice(6) as KanbanGroupKey;
    return [...(KANBAN_GROUPS.find((g) => g.key === key)?.statuses ?? [])];
  }
  if (filter.startsWith('status:')) {
    return [filter.slice(7) as ApplicationStatus];
  }
  return [];
}

@Component({
  selector: 'app-application-list',
  imports: [FormsModule, RouterLink, DatePipe, Pager, ScoreBadge, StatusBadge],
  templateUrl: './application-list.html',
  styles: `
    .board { display: grid; gap: 0.75rem; grid-template-columns: 1fr; }
    @media (min-width: 700px) { .board { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
    @media (min-width: 1200px) { .board { grid-template-columns: repeat(5, minmax(0, 1fr)); } }
    .column { background: #e9edf2; border-radius: var(--radius); padding: 0.5rem; min-height: 6rem; }
    .column h2 { font-size: 0.95rem; display: flex; justify-content: space-between; margin: 0.25rem 0.25rem 0.5rem; }
    .kcard { background: #fff; border: 1px solid var(--border); border-radius: 6px; padding: 0.6rem; margin-bottom: 0.5rem; }
    .kcard a { font-weight: 700; }
    .view-toggle { display: inline-flex; border: 1px solid var(--border); border-radius: var(--radius); overflow: hidden; }
    .view-toggle button { border: none; border-radius: 0; }
    .view-toggle button[aria-pressed='true'] { background: var(--navy); color: #fff; }
  `,
})
export class ApplicationListPage implements OnInit {
  private readonly api = inject(ApplicationsService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly view = signal<ViewMode>('table');
  protected readonly filter = signal('');
  protected readonly page = signal(0);
  protected readonly result = signal<Page<ApplicationListItem> | null>(null);
  protected readonly loading = signal(false);
  protected readonly columns = computed(() => groupByKanban(this.result()?.content ?? []));

  protected readonly groups = KANBAN_GROUPS;
  protected readonly statuses = ALL_APPLICATION_STATUSES;
  protected readonly statusLabels = APPLICATION_STATUS_LABELS;
  protected readonly country = countryName;

  ngOnInit(): void {
    this.route.queryParamMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((map) => {
      this.view.set(map.get('view') === 'kanban' ? 'kanban' : 'table');
      const group = map.get('group');
      const status = map.get('status');
      this.filter.set(group ? `group:${group}` : status ? `status:${status}` : '');
      this.page.set(Math.max(0, Number(map.get('page') ?? 0) || 0));
      this.load();
    });
  }

  private load(): void {
    const kanban = this.view() === 'kanban';
    this.loading.set(true);
    this.api
      .list({
        status: statusesForFilter(this.filter()),
        page: kanban ? 0 : this.page(),
        size: kanban ? 100 : 20,
      })
      .subscribe({
        next: (r) => {
          this.result.set(r);
          this.loading.set(false);
        },
        error: () => this.loading.set(false),
      });
  }

  private navigate(changes: { view?: ViewMode; filter?: string; page?: number }): void {
    const view = changes.view ?? this.view();
    const filter = changes.filter ?? this.filter();
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: {
        view: view === 'kanban' ? 'kanban' : null,
        group: filter.startsWith('group:') ? filter.slice(6) : null,
        status: filter.startsWith('status:') ? filter.slice(7) : null,
        page: changes.page || null,
      },
    });
  }

  protected setView(v: ViewMode): void {
    this.navigate({ view: v, page: 0 });
  }

  protected setFilter(f: string): void {
    this.navigate({ filter: f, page: 0 });
  }

  protected goPage(p: number): void {
    this.navigate({ page: p });
  }
}
