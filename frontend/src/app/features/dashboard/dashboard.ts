import { DatePipe, DecimalPipe } from '@angular/common';
import { ApplicationsService } from '../../core/api/applications.service';
import { AgendaItem } from '../../core/models';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { DashboardService } from '../../core/api/dashboard.service';
import { countryName } from '../../core/labels';
import { Dashboard } from '../../core/models';
import { ScoreBadge } from '../../shared/score-badge';
import { StatusBadge } from '../../shared/status-badge';
import { VisaBadge } from '../../shared/visa-badge';
import { AgentBar } from './agent-bar';

/** Le contrat ne précise pas l'échelle de `responseRate` : une valeur <= 1 est interprétée comme une fraction. */
export function responseRatePercent(rate: number | null | undefined): number {
  if (rate === null || rate === undefined || Number.isNaN(rate)) return 0;
  return rate <= 1 ? rate * 100 : rate;
}

@Component({
  selector: 'app-dashboard',
  imports: [RouterLink, DatePipe, DecimalPipe, AgentBar, ScoreBadge, VisaBadge, StatusBadge],
  template: `
    <div class="page">
      <div class="page-header">
        <h1>Tableau de bord</h1>
        <button type="button" class="btn btn-sm" (click)="load()" [disabled]="loading()">Actualiser</button>
      </div>
      <div aria-live="polite" class="visually-hidden">{{ loading() ? 'Chargement du tableau de bord…' : '' }}</div>

      @if (data(); as d) {
        <app-agent-bar />

        <section aria-label="Indicateurs clés" class="kpis">
          <div class="kpi">
            <span class="kpi-value">{{ d.offersDetected }}</span>
            <span class="kpi-label">Offres détectées</span>
            <span class="small muted d-block">+{{ d.offersNew24h }} en 24 h</span>
          </div>
          <a class="kpi kpi-link" routerLink="/applications" [queryParams]="{ group: 'TO_VALIDATE' }">
            <span class="kpi-value">{{ d.toValidate }}</span>
            <span class="kpi-label">À valider</span>
          </a>
          <div class="kpi">
            <span class="kpi-value">{{ d.sent }}</span>
            <span class="kpi-label">Envoyées</span>
          </div>
          <div class="kpi">
            <span class="kpi-value">{{ d.interviews }}</span>
            <span class="kpi-label">Entretiens</span>
          </div>
          <div class="kpi">
            <span class="kpi-value">{{ rate() | number: '1.0-0' }} %</span>
            <span class="kpi-label">Taux de réponse</span>
            <span class="small muted d-block">{{ d.replies }} réponse(s)</span>
          </div>
        </section>

        <div class="grid dash-grid">
          <section class="card" aria-labelledby="recent-title">
            <div class="page-header">
              <h2 id="recent-title">Offres récentes</h2>
              <a routerLink="/jobs">Toutes les offres</a>
            </div>
            <div class="table-wrap">
              <table class="responsive">
                <thead>
                  <tr>
                    <th scope="col">Poste</th>
                    <th scope="col">Pays</th>
                    <th scope="col">Score</th>
                    <th scope="col">Visa</th>
                    <th scope="col">Action</th>
                  </tr>
                </thead>
                <tbody>
                  @for (j of d.recentJobs; track j.id) {
                    <tr>
                      <td data-label="Poste">
                        <strong>{{ j.title }}</strong><br /><span class="small muted">{{ j.company }}</span>
                      </td>
                      <td data-label="Pays">{{ country(j.country) }}</td>
                      <td data-label="Score"><app-score-badge [score]="j.score" [decision]="j.decision" /></td>
                      <td data-label="Visa"><app-visa-badge [status]="j.visaStatus" /></td>
                      <td data-label="Action">
                        @if (j.applicationId) {
                          <a [routerLink]="['/applications', j.applicationId]" [attr.aria-label]="'Voir le dossier : ' + j.title">Dossier</a>
                        } @else {
                          <a [routerLink]="['/jobs', j.id]" [attr.aria-label]="'Voir l\\'offre : ' + j.title">Voir</a>
                        }
                      </td>
                    </tr>
                  } @empty {
                    <tr><td colspan="5" class="empty">Aucune offre récente.</td></tr>
                  }
                </tbody>
              </table>
            </div>
          </section>

          <section class="card" aria-labelledby="pending-title">
            <div class="page-header">
              <h2 id="pending-title">Dossiers à valider</h2>
              <a routerLink="/applications">Toutes les candidatures</a>
            </div>
            <ul class="list-plain">
              @for (a of d.pendingApplications; track a.id) {
                <li>
                  <a [routerLink]="['/applications', a.id]"><strong>{{ a.jobTitle }}</strong></a>
                  <div class="row small">
                    <span class="muted">{{ a.company }} · {{ country(a.country) }}</span>
                    <app-status-badge [status]="a.status" />
                    <app-score-badge [score]="a.score" />
                  </div>
                  <span class="small muted">Créé le {{ a.createdAt | date: 'dd/MM/yyyy' }}</span>
                </li>
              } @empty {
                <li class="empty">Aucun dossier en attente de validation.</li>
              }
            </ul>
          </section>

          <section class="card" aria-labelledby="agenda-title">
            <div class="page-header">
              <h2 id="agenda-title">Prochaines échéances</h2>
              <a routerLink="/agenda">Toutes les échéances</a>
            </div>
            <ul class="list-plain">
              @for (it of agenda(); track $index) {
                <li>
                  <a [routerLink]="it.link"><strong>{{ it.title }}</strong></a>
                  <div class="small" [class.overdue]="it.overdue">
                    {{ it.type === 'INTERVIEW' ? (it.at | date: 'EEEE d MMMM, HH:mm') : (it.at | date: 'EEEE d MMMM') }}
                    @if (it.detail) {
                      <span class="muted"> · {{ it.detail }}</span>
                    }
                  </div>
                </li>
              } @empty {
                <li class="empty">Aucun entretien, date limite ou relance à venir.</li>
              }
            </ul>
          </section>
        </div>
      } @else if (!loading()) {
        <p class="card empty">Impossible de charger le tableau de bord.</p>
      } @else {
        <p class="card empty">Chargement…</p>
      }
    </div>
  `,
  styles: `
    .d-block { display: block; }
    .overdue { color: var(--pomegranate); font-weight: 600; }
    .kpi-link { text-decoration: none; color: inherit; }
    .kpi-link:hover { border-color: var(--accent); }
    @media (min-width: 1100px) { .dash-grid { grid-template-columns: 3fr 2fr; } }
  `,
})
export class DashboardPage implements OnInit {
  private readonly api = inject(DashboardService);
  private readonly apps = inject(ApplicationsService);
  protected readonly agenda = signal<AgendaItem[]>([]);
  protected readonly data = signal<Dashboard | null>(null);
  protected readonly loading = signal(true);
  protected readonly rate = computed(() => responseRatePercent(this.data()?.responseRate));
  protected readonly country = countryName;

  ngOnInit(): void {
    this.load();
    this.apps.agenda().subscribe({ next: (list) => this.agenda.set(list.slice(0, 5)), error: () => this.agenda.set([]) });
  }

  protected load(): void {
    this.loading.set(true);
    this.api.get().subscribe({
      next: (d) => {
        this.data.set(d);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

}
