import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { AdminService } from '../../core/api/admin.service';
import { RUN_STATUS_LABELS, WORKFLOW_LABELS } from '../../core/labels';
import { AdminRun, AdminStats } from '../../core/models';
import { SourcesCard } from '../settings/sources-card';

@Component({
  selector: 'app-admin-page',
  imports: [DatePipe, SourcesCard],
  template: `
    <div class="page">
      <div class="page-header"><h1>Administration</h1></div>

      @if (stats(); as s) {
        <section class="kpis" aria-label="Indicateurs des dernières 24 heures">
          <div class="kpi"><span class="kpi-value">{{ s.users }}</span><span class="kpi-label">Utilisateurs</span></div>
          <div class="kpi"><span class="kpi-value">{{ s.activeAgents }}</span><span class="kpi-label">Agents actifs</span></div>
          <div class="kpi"><span class="kpi-value">{{ s.runs24h }}</span><span class="kpi-label">Exécutions (24 h)</span></div>
          <div class="kpi"><span class="kpi-value">{{ s.failedRuns24h }}</span><span class="kpi-label">Échecs (24 h)</span></div>
          <div class="kpi"><span class="kpi-value">{{ s.sends24h }}</span><span class="kpi-label">Envois (24 h)</span></div>
          <div class="kpi"><span class="kpi-value">{{ s.aiCalls24h }}</span><span class="kpi-label">Appels IA (24 h)</span></div>
        </section>
      }

      <app-sources-card />

      <section class="card" aria-labelledby="runs-title">
        <h2 id="runs-title">Exécutions en échec</h2>
        @if (!runs().length) {
          <p class="empty">Aucune exécution en échec.</p>
        } @else {
          <div class="table-wrap">
            <table>
              <thead><tr><th>Début</th><th>Workflow</th><th>Statut</th><th>Code d'erreur</th></tr></thead>
              <tbody>
                @for (r of runs(); track r.id) {
                  <tr>
                    <td>{{ r.startedAt | date: 'dd/MM/yyyy HH:mm' }}</td>
                    <td>{{ workflowLabels[r.workflow] }}</td>
                    <td>{{ runLabels[r.status] }}</td>
                    <td>{{ r.errorCode ?? '—' }}</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      </section>
    </div>
  `,
})
export class AdminPage implements OnInit {
  private readonly api = inject(AdminService);
  protected readonly stats = signal<AdminStats | null>(null);
  protected readonly runs = signal<AdminRun[]>([]);
  protected readonly runLabels = RUN_STATUS_LABELS;
  protected readonly workflowLabels = WORKFLOW_LABELS;

  ngOnInit(): void {
    this.api.stats().subscribe((s) => this.stats.set(s));
    this.api.runs('FAILED').subscribe((r) => this.runs.set(r));
  }
}
