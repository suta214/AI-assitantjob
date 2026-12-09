import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AdminService } from '../../core/api/admin.service';
import { RUN_STATUS_LABELS, SOURCE_TYPE_LABELS, WORKFLOW_LABELS } from '../../core/labels';
import { AdminRun, AdminStats, Source, SourceCreateRequest } from '../../core/models';
import { ToastService } from '../../core/toast.service';

@Component({
  selector: 'app-admin-page',
  imports: [DatePipe, FormsModule],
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

      <section class="card" aria-labelledby="sources-title">
        <h2 id="sources-title">Sources d'opportunités</h2>
        <div class="table-wrap">
          <table>
            <thead><tr><th>Nom</th><th>Type</th><th>URL</th><th>Dernière collecte</th><th>Active</th></tr></thead>
            <tbody>
              @for (src of sources(); track src.id) {
                <tr>
                  <td>{{ src.name }}</td>
                  <td>{{ sourceLabels[src.type] }}</td>
                  <td class="small">{{ src.baseUrl }}</td>
                  <td>{{ src.lastSync ? (src.lastSync | date: 'dd/MM/yyyy HH:mm') : '—' }}</td>
                  <td><input type="checkbox" [checked]="src.enabled" (change)="toggle(src)" [attr.aria-label]="'Activer ' + src.name" /></td>
                </tr>
              }
            </tbody>
          </table>
        </div>
        <form class="form-grid" (ngSubmit)="create()" aria-label="Ajouter une source">
          <label class="field"><span class="field-label">Nom</span><input name="name" [(ngModel)]="draft.name" required /></label>
          <label class="field"><span class="field-label">Type</span>
            <select name="type" [(ngModel)]="draft.type"><option value="RSS">RSS</option><option value="API">API</option></select>
          </label>
          <label class="field"><span class="field-label">URL (https)</span><input name="baseUrl" type="url" [(ngModel)]="draft.baseUrl" required /></label>
          <label class="field"><span class="field-label">Conditions d'utilisation vérifiées</span><input name="termsNote" [(ngModel)]="draft.termsNote" required /></label>
          <div class="row end"><button type="submit" class="btn btn-primary">Ajouter (désactivée)</button></div>
        </form>
      </section>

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
  private readonly toasts = inject(ToastService);
  protected readonly stats = signal<AdminStats | null>(null);
  protected readonly sources = signal<Source[]>([]);
  protected readonly runs = signal<AdminRun[]>([]);
  protected readonly sourceLabels = SOURCE_TYPE_LABELS;
  protected readonly runLabels = RUN_STATUS_LABELS;
  protected readonly workflowLabels = WORKFLOW_LABELS;
  protected draft: SourceCreateRequest = this.emptyDraft();

  ngOnInit(): void {
    this.api.stats().subscribe((s) => this.stats.set(s));
    this.loadSources();
    this.api.runs('FAILED').subscribe((r) => this.runs.set(r));
  }

  protected toggle(src: Source): void {
    this.api.updateSource(src.id, { enabled: !src.enabled, termsNote: src.termsNote ?? '' }).subscribe(() => this.loadSources());
  }

  protected create(): void {
    if (!this.draft.baseUrl.startsWith('https://')) {
      this.toasts.error('URL invalide', "L'URL doit commencer par https://");
      return;
    }
    this.api.createSource({ ...this.draft, enabled: false }).subscribe(() => {
      this.draft = this.emptyDraft();
      this.toasts.success('Source ajoutée', 'Activez-la après vérification de ses conditions d’utilisation.');
      this.loadSources();
    });
  }

  private loadSources(): void {
    this.api.sources().subscribe((s) => this.sources.set(s));
  }

  private emptyDraft(): SourceCreateRequest {
    return { name: '', type: 'RSS', baseUrl: '', termsNote: '', enabled: false };
  }
}
