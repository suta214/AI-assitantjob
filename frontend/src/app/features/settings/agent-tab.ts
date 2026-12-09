import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AgentService } from '../../core/api/agent.service';
import { AGENT_STATUS_LABELS, COMMON_TIMEZONES, RUN_STATUS_LABELS, WORKFLOW_LABELS } from '../../core/labels';
import { AgentMode, AgentRun, AgentSettings, AgentState, Page } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { Pager } from '../../shared/pager';

export function validateAgentSettings(s: AgentSettings): string {
  const int = (v: number, min: number, max: number) => Number.isInteger(v) && v >= min && v <= max;
  if (!int(s.dailySendQuota, 0, 20)) return "Le quota d'envois quotidien doit être un entier entre 0 et 20.";
  if (!int(s.searchHour, 0, 23)) return "L'heure de recherche doit être comprise entre 0 et 23.";
  if (!int(s.followUpDays, 3, 30)) return 'Le délai de relance doit être compris entre 3 et 30 jours.';
  if (!int(s.activeFrom, 0, 23) || !int(s.activeTo, 0, 23)) return "Les heures d'activité doivent être comprises entre 0 et 23.";
  if (!s.timezone?.trim()) return 'Le fuseau horaire est requis.';
  return '';
}

@Component({
  selector: 'app-agent-tab',
  imports: [FormsModule, DatePipe, Pager],
  template: `
    @if (state(); as st) {
      <section class="card" aria-labelledby="agent-status-title">
        <h2 id="agent-status-title">État de l'agent</h2>
        <dl class="meta">
          <dt>Statut</dt>
          <dd><strong>{{ statusLabels[st.status] }}</strong></dd>
          <dt>Envois aujourd'hui</dt>
          <dd>{{ st.sentToday }} / {{ st.dailySendQuota }}</dd>
          <dt>Dernière exécution</dt>
          <dd>
            @if (st.lastRun; as r) {
              {{ r.startedAt | date: 'dd/MM/yyyy HH:mm' }} — {{ workflowLabels[r.workflow] }} ({{ runLabels[r.status] }})
            } @else {
              —
            }
          </dd>
          <dt>Prochaine exécution</dt>
          <dd>{{ st.nextRunAt ? (st.nextRunAt | date: 'dd/MM/yyyy HH:mm') : '—' }}</dd>
        </dl>
        @if (st.lastError) {
          <p class="alert alert-warning mt-1"><strong>Dernière erreur :</strong> {{ st.lastError }}</p>
        }
        <div class="row mt-1">
          <button type="button" class="btn btn-primary" (click)="runNow()" [disabled]="!!busy()">
            @if (busy() === 'run') {
              <span class="spinner" aria-hidden="true"></span>
            }
            Lancer une recherche maintenant
          </button>
          @if (st.status === 'ACTIVE') {
            <button type="button" class="btn" (click)="act('pause')" [disabled]="!!busy()">Suspendre</button>
          } @else {
            <button type="button" class="btn" (click)="act('resume')" [disabled]="!!busy()">Reprendre</button>
          }
          @if (st.status !== 'STOPPED') {
            <button type="button" class="btn btn-danger" (click)="act('stop')" [disabled]="!!busy()">Arrêter</button>
          }
        </div>
        <div aria-live="polite" class="visually-hidden">{{ live() }}</div>
      </section>

      <form class="card" (ngSubmit)="save()" aria-labelledby="agent-settings-title">
        <h2 id="agent-settings-title">Réglages</h2>
        <fieldset>
          <legend>Mode de fonctionnement</legend>
          @for (m of modes; track m.value) {
            <div class="mode">
              <div class="check">
                <input type="radio" name="mode" [id]="'mode-' + m.value" [value]="m.value" [(ngModel)]="settings.mode"
                  [attr.aria-describedby]="'mode-' + m.value + '-d'" />
                <label [for]="'mode-' + m.value"><strong>{{ m.label }}</strong></label>
              </div>
              <p class="small muted" [id]="'mode-' + m.value + '-d'">{{ m.description }}</p>
            </div>
          }
          @if (settings.mode === 'AUTO') {
            <div class="alert alert-warning" role="note">
              <strong>Attention :</strong> en mode automatique encadré, l'agent peut envoyer sans action de votre part des
              dossiers que vous avez déjà approuvés, dans la limite du quota quotidien et des heures d'activité.
              Aucun dossier non approuvé n'est jamais envoyé. Vérifiez régulièrement vos candidatures.
            </div>
          }
        </fieldset>
        <div class="form-grid cols-3">
          <div class="field">
            <label for="ag-quota">Quota d'envois par jour (0–20)</label>
            <input id="ag-quota" name="quota" type="number" min="0" max="20" [(ngModel)]="settings.dailySendQuota" />
          </div>
          <div class="field">
            <label for="ag-hour">Heure de recherche (0–23)</label>
            <input id="ag-hour" name="searchHour" type="number" min="0" max="23" [(ngModel)]="settings.searchHour" />
          </div>
          <div class="field">
            <label for="ag-tz">Fuseau horaire</label>
            <input id="ag-tz" name="timezone" type="text" list="ag-tz-list" [(ngModel)]="settings.timezone" />
            <datalist id="ag-tz-list">
              @for (tz of timezones; track tz) {
                <option [value]="tz"></option>
              }
            </datalist>
          </div>
          <div class="field">
            <label for="ag-fu">Relance après (jours, 3–30)</label>
            <input id="ag-fu" name="followUpDays" type="number" min="3" max="30" [(ngModel)]="settings.followUpDays" />
          </div>
          <div class="field">
            <label for="ag-from">Actif à partir de (heure)</label>
            <input id="ag-from" name="activeFrom" type="number" min="0" max="23" [(ngModel)]="settings.activeFrom" />
          </div>
          <div class="field">
            <label for="ag-to">Actif jusqu'à (heure)</label>
            <input id="ag-to" name="activeTo" type="number" min="0" max="23" [(ngModel)]="settings.activeTo" />
          </div>
        </div>
        @if (formError()) {
          <p class="field-error" role="alert">{{ formError() }}</p>
        }
        <div class="row end">
          <button type="submit" class="btn btn-primary" [disabled]="busy() === 'save'">Enregistrer les réglages</button>
        </div>
      </form>
    } @else {
      <p class="card empty">Chargement…</p>
    }

    <section class="card" aria-labelledby="runs-title">
      <h2 id="runs-title">Historique des exécutions</h2>
      <div class="table-wrap">
        <table class="responsive">
          <thead>
            <tr>
              <th scope="col">Début</th>
              <th scope="col">Traitement</th>
              <th scope="col">Statut</th>
              <th scope="col">Durée</th>
              <th scope="col">Résumé</th>
            </tr>
          </thead>
          <tbody>
            @for (r of runs()?.content ?? []; track r.id) {
              <tr>
                <td data-label="Début">{{ r.startedAt | date: 'dd/MM/yyyy HH:mm' }}</td>
                <td data-label="Traitement">{{ workflowLabels[r.workflow] ?? r.workflow }}</td>
                <td data-label="Statut">
                  <span class="badge" [class]="runClass(r)">{{ runLabels[r.status] ?? r.status }}</span>
                </td>
                <td data-label="Durée">{{ duration(r) }}</td>
                <td data-label="Résumé">
                  {{ r.summary ?? '' }}
                  @if (r.errorCode) {
                    <span class="small muted">({{ r.errorCode }})</span>
                  }
                </td>
              </tr>
            } @empty {
              <tr><td colspan="5" class="empty">Aucune exécution.</td></tr>
            }
          </tbody>
        </table>
      </div>
      @if (runs(); as r) {
        <app-pager [page]="r.page" [totalPages]="r.totalPages" [totalElements]="r.totalElements" (pageChange)="loadRuns($event)" />
      }
    </section>
  `,
  styles: `.mode { margin-bottom: 0.5rem; } .mode p { margin: 0 0 0 1.65rem; }`,
})
export class AgentTab implements OnInit {
  private readonly api = inject(AgentService);
  private readonly toasts = inject(ToastService);

  protected readonly state = signal<AgentState | null>(null);
  protected readonly runs = signal<Page<AgentRun> | null>(null);
  protected readonly busy = signal('');
  protected readonly live = signal('');
  protected readonly formError = signal('');
  protected settings: AgentSettings = {
    mode: 'ASSISTED',
    dailySendQuota: 5,
    searchHour: 8,
    timezone: 'Africa/Casablanca',
    followUpDays: 7,
    activeFrom: 8,
    activeTo: 20,
  };

  protected readonly statusLabels = AGENT_STATUS_LABELS;
  protected readonly runLabels = RUN_STATUS_LABELS;
  protected readonly workflowLabels = WORKFLOW_LABELS;
  protected readonly timezones = COMMON_TIMEZONES;
  protected readonly modes: { value: AgentMode; label: string; description: string }[] = [
    {
      value: 'OBSERVATION',
      label: 'Observation',
      description: "L'agent recherche et note les offres, sans préparer de dossier ni rien envoyer.",
    },
    {
      value: 'ASSISTED',
      label: 'Assisté (défaut)',
      description:
        "L'agent prépare les dossiers des offres pertinentes ; vous relisez, approuvez et déclenchez vous-même chaque envoi.",
    },
    {
      value: 'AUTO',
      label: 'Automatique encadré',
      description:
        "L'agent peut envoyer les dossiers que vous avez approuvés, dans la limite du quota et des heures d'activité.",
    },
  ];

  ngOnInit(): void {
    this.api.get().subscribe({ next: (s) => this.setState(s), error: () => undefined });
    this.loadRuns(0);
  }

  private setState(s: AgentState): void {
    this.state.set(s);
    this.settings = {
      mode: s.mode,
      dailySendQuota: s.dailySendQuota,
      searchHour: s.searchHour,
      timezone: s.timezone,
      followUpDays: s.followUpDays,
      activeFrom: s.activeFrom,
      activeTo: s.activeTo,
    };
  }

  protected loadRuns(page: number): void {
    this.api.runs(page, 10).subscribe({ next: (r) => this.runs.set(r), error: () => undefined });
  }

  protected act(action: 'pause' | 'resume' | 'stop'): void {
    this.busy.set(action);
    const call = action === 'pause' ? this.api.pause() : action === 'resume' ? this.api.resume() : this.api.stop();
    call.subscribe({
      next: (s) => {
        this.busy.set('');
        this.setState(s);
        this.live.set(`Agent : ${AGENT_STATUS_LABELS[s.status]}.`);
      },
      error: () => this.busy.set(''),
    });
  }

  protected runNow(): void {
    this.busy.set('run');
    this.api.run().subscribe({
      next: () => {
        this.busy.set('');
        this.toasts.success('Recherche lancée', 'Les résultats apparaîtront dans quelques minutes.');
        this.live.set('Recherche lancée.');
        this.loadRuns(0);
      },
      error: () => this.busy.set(''),
    });
  }

  protected save(): void {
    const s = { ...this.settings, timezone: this.settings.timezone.trim() };
    const err = validateAgentSettings(s);
    this.formError.set(err);
    if (err) return;
    this.busy.set('save');
    this.api.updateSettings(s).subscribe({
      next: (st) => {
        this.busy.set('');
        this.setState(st);
        this.toasts.success('Réglages enregistrés');
      },
      error: () => this.busy.set(''),
    });
  }

  protected runClass(r: AgentRun): string {
    switch (r.status) {
      case 'SUCCESS':
        return 'badge badge-success';
      case 'PARTIAL':
      case 'TIMEOUT':
        return 'badge badge-warning';
      case 'FAILED':
        return 'badge badge-danger';
      default:
        return 'badge badge-info';
    }
  }

  protected duration(r: AgentRun): string {
    if (!r.endedAt) return '—';
    const ms = new Date(r.endedAt).getTime() - new Date(r.startedAt).getTime();
    if (!Number.isFinite(ms) || ms < 0) return '—';
    const sec = Math.round(ms / 1000);
    return sec < 60 ? `${sec} s` : `${Math.floor(sec / 60)} min ${sec % 60} s`;
  }
}
