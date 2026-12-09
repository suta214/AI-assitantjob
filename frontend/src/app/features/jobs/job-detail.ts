import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { ApplicationsService } from '../../core/api/applications.service';
import { JobsService } from '../../core/api/jobs.service';
import {
  APPLICATION_STATUS_LABELS,
  CONTRACT_TYPE_LABELS,
  countryName,
  CRITERION_STATUS_ICONS,
  CRITERION_STATUS_LABELS,
  DECISION_LABELS,
  ELIGIBILITY_LABELS,
  REMOTE_TYPE_LABELS,
} from '../../core/labels';
import { CriterionStatus, JobDetail } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { ScoreBadge } from '../../shared/score-badge';
import { VisaBadge } from '../../shared/visa-badge';

/** N'autorise que les liens http(s) pour le lien source (le contenu des offres n'est pas fiable). */
export function safeExternalUrl(url: string | null | undefined): string | null {
  if (!url) return null;
  try {
    const u = new URL(url);
    return u.protocol === 'https:' || u.protocol === 'http:' ? u.href : null;
  } catch {
    return null;
  }
}

@Component({
  selector: 'app-job-detail',
  imports: [RouterLink, DatePipe, DecimalPipe, ScoreBadge, VisaBadge],
  templateUrl: './job-detail.html',
  styles: `
    .crit-MET { color: var(--success); }
    .crit-PARTIAL { color: var(--warning); }
    .crit-MISSING { color: var(--danger); }
    .crit-UNCERTAIN { color: var(--info); }
    .crit-icon { font-weight: 800; margin-right: 0.3rem; }
    .description { max-height: 40rem; overflow: auto; }
    @media (min-width: 1000px) { .detail-grid { grid-template-columns: 3fr 2fr; } }
  `,
})
export class JobDetailPage {
  private readonly api = inject(JobsService);
  private readonly apps = inject(ApplicationsService);
  private readonly router = inject(Router);
  private readonly toasts = inject(ToastService);

  /** Paramètre de route `:id`. */
  readonly id = input.required<string>();

  protected readonly job = signal<JobDetail | null>(null);
  protected readonly loading = signal(true);
  protected readonly busy = signal<'' | 'match' | 'save' | 'archive' | 'prepare'>('');
  protected readonly status = signal('');

  protected readonly sourceUrl = computed(() => safeExternalUrl(this.job()?.canonicalUrl));
  protected readonly blocked = computed(() => {
    const j = this.job();
    return j?.decision === 'BLOCKED' || j?.match?.decision === 'BLOCKED' || j?.match?.eligibility === 'BLOCKED';
  });
  protected readonly blockReason = computed(() => {
    const blockers = this.job()?.match?.blockers ?? [];
    return blockers.length ? blockers.join(' ; ') : 'Incompatibilité impérative détectée avec votre profil.';
  });

  protected readonly country = countryName;
  protected readonly remoteLabels = REMOTE_TYPE_LABELS;
  protected readonly contractLabels = CONTRACT_TYPE_LABELS;
  protected readonly decisionLabels = DECISION_LABELS;
  protected readonly eligibilityLabels = ELIGIBILITY_LABELS;
  protected readonly statusLabels = APPLICATION_STATUS_LABELS;

  constructor() {
    effect(() => {
      const id = this.id();
      untracked(() => this.load(id));
    });
  }

  private load(id: string): void {
    this.loading.set(true);
    this.api.get(id).subscribe({
      next: (j) => {
        this.job.set(j);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

  protected critLabel(s: CriterionStatus): string {
    return CRITERION_STATUS_LABELS[s] ?? s;
  }

  protected critIcon(s: CriterionStatus): string {
    return CRITERION_STATUS_ICONS[s] ?? '';
  }

  protected recompute(): void {
    const j = this.job();
    if (!j) return;
    this.busy.set('match');
    this.status.set('Recalcul du score en cours…');
    this.api.match(j.id).subscribe({
      next: (m) => {
        this.busy.set('');
        this.job.set({ ...j, match: m, score: m.score, decision: m.decision });
        this.status.set(`Score recalculé : ${Math.round(m.score)} sur 100.`);
      },
      error: () => {
        this.busy.set('');
        this.status.set('');
      },
    });
  }

  protected toggleSaved(): void {
    const j = this.job();
    if (!j) return;
    this.busy.set('save');
    this.api.setSaved(j.id, !j.saved).subscribe({
      next: () => {
        this.busy.set('');
        this.job.set({ ...j, saved: !j.saved });
        this.toasts.success(!j.saved ? 'Offre sauvegardée' : 'Offre retirée des sauvegardes');
      },
      error: () => this.busy.set(''),
    });
  }

  protected toggleArchived(): void {
    const j = this.job();
    if (!j) return;
    this.busy.set('archive');
    this.api.setArchived(j.id, !j.archived).subscribe({
      next: () => {
        this.busy.set('');
        this.job.set({ ...j, archived: !j.archived });
        this.toasts.success(!j.archived ? 'Offre archivée' : 'Offre désarchivée');
      },
      error: () => this.busy.set(''),
    });
  }

  protected prepare(): void {
    const j = this.job();
    if (!j || this.blocked()) return;
    this.busy.set('prepare');
    this.status.set('Création du dossier…');
    this.apps.create(j.id).subscribe({
      next: (app) => {
        this.busy.set('');
        void this.router.navigate(['/applications', app.id]);
      },
      error: (err: unknown) => {
        this.busy.set('');
        // 409 : un dossier existe déjà ; on y redirige si on connaît son identifiant.
        if (err instanceof HttpErrorResponse && err.status === 409 && j.applicationId) {
          void this.router.navigate(['/applications', j.applicationId]);
        }
      },
    });
  }
}
