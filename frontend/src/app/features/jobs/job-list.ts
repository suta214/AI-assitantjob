import { DatePipe } from '@angular/common';
import { Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, ParamMap, Router, RouterLink } from '@angular/router';
import { JobsService } from '../../core/api/jobs.service';
import {
  APPLICATION_STATUS_LABELS,
  COMMON_COUNTRIES,
  CONTRACT_TYPE_LABELS,
  countryName,
  DECISION_LABELS,
  REMOTE_TYPE_LABELS,
  VISA_LABELS,
} from '../../core/labels';
import { FAMILY_ICONS, FAMILY_SHORT } from '../../core/campaign-labels';
import { Decision, JobDetail, JobListItem, JobSearchParams, OfferAvailability, OpportunityFamily, Page, VisaStatus } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { Pager } from '../../shared/pager';
import { ScoreBadge } from '../../shared/score-badge';
import { VisaBadge } from '../../shared/visa-badge';
import { safeExternalUrl } from '../../shared/external-url';
import { ImportJobDialog } from './import-job-dialog';

interface JobFilters {
  q: string;
  country: string;
  family: OpportunityFamily | '';
  minScore: number | null;
  visa: VisaStatus | '';
  decision: Decision | '';
  saved: boolean;
  includeExpired: boolean;
  sort: 'score' | 'date';
}

const EMPTY_FILTERS: JobFilters = {
  q: '',
  country: '',
  family: '',
  minScore: null,
  visa: '',
  decision: '',
  saved: false,
  includeExpired: false,
  sort: 'score',
};

export function filtersFromParams(map: ParamMap): { filters: JobFilters; page: number } {
  const num = (v: string | null) => (v !== null && v !== '' && !Number.isNaN(Number(v)) ? Number(v) : null);
  return {
    filters: {
      q: map.get('q') ?? '',
      country: map.get('country') ?? '',
      family: (map.get('family') as OpportunityFamily | null) ?? '',
      minScore: num(map.get('minScore')),
      visa: (map.get('visa') as VisaStatus | null) ?? '',
      decision: (map.get('decision') as Decision | null) ?? '',
      saved: map.get('saved') === 'true',
      includeExpired: map.get('includeExpired') === 'true',
      sort: map.get('sort') === 'date' ? 'date' : 'score',
    },
    page: Math.max(0, num(map.get('page')) ?? 0),
  };
}

@Component({
  selector: 'app-job-list',
  imports: [FormsModule, RouterLink, DatePipe, Pager, ScoreBadge, VisaBadge, ImportJobDialog],
  templateUrl: './job-list.html',
  styles: `
    .filters { display: grid; gap: 0 1rem; grid-template-columns: 1fr; }
    @media (min-width: 700px) { .filters { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
    @media (min-width: 1100px) { .filters { grid-template-columns: 2fr 1fr 1fr 1fr 1fr 1fr; } }
    .job { display: flex; flex-direction: column; gap: 0.35rem; }
    .job h2 { font-size: 1.05rem; margin: 0; }
    .job-meta { display: flex; flex-wrap: wrap; gap: 0.4rem 0.9rem; font-size: 0.875rem; color: var(--muted); }
    .job.expired { opacity: 0.75; }
  `,
})
export class JobListPage implements OnInit {
  protected readonly safeUrl = safeExternalUrl;
  protected readonly familyShort = FAMILY_SHORT;
  protected readonly familyIcons = FAMILY_ICONS;
  protected readonly families = Object.keys(FAMILY_SHORT) as OpportunityFamily[];
  protected readonly availabilityLabels: Record<OfferAvailability, string> = {
    OPEN: 'Candidatures ouvertes',
    CLOSED: 'Candidatures fermées',
    TO_VERIFY: 'Statut à vérifier',
  };
  protected deadlinePassed(j: JobListItem): boolean {
    return !!j.deadlineAt && new Date(j.deadlineAt).getTime() < Date.now();
  }
  private readonly api = inject(JobsService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly toasts = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);

  protected filters: JobFilters = { ...EMPTY_FILTERS };
  protected readonly result = signal<Page<JobListItem> | null>(null);
  protected readonly loading = signal(false);
  protected readonly importOpen = signal(false);

  protected readonly countries = COMMON_COUNTRIES;
  protected readonly visaOptions = Object.entries(VISA_LABELS) as [VisaStatus, string][];
  protected readonly decisionOptions = Object.entries(DECISION_LABELS) as [Decision, string][];
  protected readonly country = countryName;
  protected readonly remoteLabels = REMOTE_TYPE_LABELS;
  protected readonly contractLabels = CONTRACT_TYPE_LABELS;
  protected readonly statusLabels = APPLICATION_STATUS_LABELS;

  ngOnInit(): void {
    this.route.queryParamMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((map) => {
      const { filters, page } = filtersFromParams(map);
      this.filters = filters;
      this.load(page);
    });
  }

  private load(page: number): void {
    const f = this.filters;
    const params: JobSearchParams = {
      q: f.q || undefined,
      country: f.country || undefined,
      family: f.family || undefined,
      minScore: f.minScore ?? undefined,
      visa: f.visa || undefined,
      decision: f.decision || undefined,
      saved: f.saved || undefined,
      includeExpired: f.includeExpired || undefined,
      sort: f.sort,
      page,
      size: 20,
    };
    this.loading.set(true);
    this.api.search(params).subscribe({
      next: (res) => {
        this.result.set(res);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

  private navigate(page: number): void {
    const f = this.filters;
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: {
        q: f.q || null,
        country: f.country ? f.country.toUpperCase() : null,
        family: f.family || null,
        minScore: f.minScore ?? null,
        visa: f.visa || null,
        decision: f.decision || null,
        saved: f.saved || null,
        includeExpired: f.includeExpired || null,
        sort: f.sort === 'score' ? null : f.sort,
        page: page || null,
      },
    });
  }

  protected apply(): void {
    this.navigate(0);
  }

  protected reset(): void {
    this.filters = { ...EMPTY_FILTERS };
    this.navigate(0);
  }

  protected goPage(page: number): void {
    this.navigate(page);
  }

  protected toggleSaved(job: JobListItem): void {
    const next = !job.saved;
    this.api.setSaved(job.id, next).subscribe(() => {
      this.result.update((r) =>
        r ? { ...r, content: r.content.map((j) => (j.id === job.id ? { ...j, saved: next } : j)) } : r,
      );
      this.toasts.success(next ? 'Offre sauvegardée' : 'Offre retirée des sauvegardes');
    });
  }

  protected onImported(job: JobDetail): void {
    this.importOpen.set(false);
    this.toasts.success('Offre importée', job.title);
    void this.router.navigate(['/jobs', job.id]);
  }
}
