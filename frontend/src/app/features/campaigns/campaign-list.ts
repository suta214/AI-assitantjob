import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnDestroy, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { CampaignsService } from '../../core/api/campaigns.service';
import {
  CAMPAIGN_MODE_LABELS,
  CAMPAIGN_STATUS_LABELS,
  EXECUTION_STATUS_LABELS,
  FAMILY_ICONS,
  FAMILY_SHORT,
} from '../../core/campaign-labels';
import { Campaign, CampaignStatus } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { Dialog } from '../../shared/dialog';
import { ZonedDatePipe } from '../../shared/zoned-date.pipe';
import { categoriesSummary, geoSummary, scheduleSummary } from './campaign-summary';

type Action = 'activate' | 'pause' | 'resume' | 'archive' | 'duplicate';

@Component({
  selector: 'app-campaign-list',
  imports: [FormsModule, DatePipe, RouterLink, Dialog, ZonedDatePipe],
  template: `
    <div class="page">
      <div class="page-header">
        <h1>Mes campagnes de recherche</h1>
        <div class="row head-actions">
          @if (activeCount() > 0) {
            <button type="button" class="btn btn-danger" (click)="confirmStop.set(true)">⛔ Tout arrêter</button>
          }
          <a routerLink="/campaigns/new" class="btn btn-primary">+ Nouvelle campagne</a>
        </div>
      </div>
      <p class="muted intro">
        Une campagne = un objectif de recherche (par exemple « Informatique au Maroc » ou « Masters en Allemagne »).
        Chacune a ses propres pays, critères, horaires et règles de candidature. Vous pouvez en avoir plusieurs en même temps.
      </p>
      <div aria-live="polite" class="visually-hidden">{{ status() }}</div>

      <div class="row filters">
        <div class="check">
          <input id="cl-arch" type="checkbox" [ngModel]="showArchived()" (ngModelChange)="showArchived.set($event); load()" />
          <label for="cl-arch">Afficher les campagnes archivées</label>
        </div>
        <span class="spacer"></span>
        <span class="small muted">{{ activeCount() }} active(s) sur {{ campaigns().length }}</span>
      </div>

      @if (loading()) {
        <p class="card empty">Chargement…</p>
      } @else if (!campaigns().length) {
        <div class="card empty-state">
          <p class="big" aria-hidden="true">🎯</p>
          <h2>Aucune campagne pour l'instant</h2>
          <p class="muted">Exemples : emplois informatiques au Maroc, masters en Allemagne et en Italie, Ausbildung en Allemagne,
            emplois avec visa sponsorship en Australie, bourses d'études dans le monde entier.</p>
          <a routerLink="/campaigns/new" class="btn btn-primary">Créer ma première campagne</a>
        </div>
      } @else {
        <ul class="camp-grid" role="list">
          @for (c of campaigns(); track c.id) {
            <li class="card camp" [class.dim]="c.status === 'ARCHIVED' || c.status === 'ENDED'">
              <div class="camp-head">
                <span class="fam" [attr.title]="familyShort[c.family]" aria-hidden="true">{{ familyIcons[c.family] }}</span>
                <div class="camp-title">
                  <h2><a [routerLink]="['/campaigns', c.id]">{{ c.name }}</a></h2>
                  <span class="small muted">{{ familyShort[c.family] }} · {{ categories(c) }}</span>
                </div>
                <span class="badge" [class]="'badge ' + statusClass(c.status)">{{ statusLabels[c.status] }}</span>
              </div>
              <dl class="camp-facts">
                <div><dt>Zone</dt><dd>
                  @for (code of c.criteria.geo.countries.slice(0, 6); track code) {
                    <img class="flag" [src]="'/flags/' + code.toLowerCase() + '.svg'" alt="" width="18" height="13" />
                  }
                  {{ geo(c) }}</dd></div>
                <div><dt>Mode</dt><dd>{{ modeLabels[c.mode] }}</dd></div>
                <div><dt>Recherche</dt><dd>{{ schedule(c) }}</dd></div>
                @if (c.status === 'ACTIVE' && c.nextRunAt) {
                  <div><dt>Prochaine</dt><dd>{{ c.nextRunAt | zonedDate: c.schedule.timezone }}</dd></div>
                }
                @if (c.endsOn) {
                  <div><dt>Jusqu'au</dt><dd>{{ c.endsOn | date: 'd MMM y' }}</dd></div>
                }
              </dl>
              @if (c.lastExecution; as e) {
                <div class="last-run" [class.running]="e.status === 'PENDING' || e.status === 'RUNNING'" [class.failed]="e.status === 'FAILED'">
                  <strong>Dernière recherche</strong> · {{ e.startedAt | date: 'd MMM, HH:mm' }} · {{ execLabels[e.status] }}
                  @if (e.status === 'PENDING' || e.status === 'RUNNING') {
                    <span class="spinner" aria-hidden="true"></span>
                  } @else if (e.summary) {
                    <p class="small">{{ e.summary }}</p>
                  }
                  @if (e.newCount > 0) {
                    <a routerLink="/jobs" class="small">Voir les offres →</a>
                  }
                </div>
              }
              <div class="row actions">
                @if (c.status !== 'ARCHIVED') {
                  <button type="button" class="btn btn-sm" (click)="search(c)"
                    [disabled]="busy() || c.lastExecution?.status === 'PENDING' || c.lastExecution?.status === 'RUNNING'">🔍 Lancer une recherche</button>
                }
                @switch (c.status) {
                  @case ('ACTIVE') {
                    <button type="button" class="btn btn-sm" (click)="run(c, 'pause')" [disabled]="busy()">⏸ Mettre en pause</button>
                  }
                  @case ('PAUSED') {
                    <button type="button" class="btn btn-sm btn-primary" (click)="run(c, 'resume')" [disabled]="busy()">▶ Reprendre</button>
                  }
                  @case ('ARCHIVED') {}
                  @default {
                    <button type="button" class="btn btn-sm btn-primary" (click)="run(c, 'activate')" [disabled]="busy()">▶ Activer</button>
                  }
                }
                @if (c.status !== 'ARCHIVED') {
                  <a class="btn btn-sm" [routerLink]="['/campaigns', c.id]">Modifier</a>
                }
                <button type="button" class="btn btn-sm" (click)="run(c, 'duplicate')" [disabled]="busy()">Dupliquer</button>
                @if (c.status !== 'ARCHIVED') {
                  <button type="button" class="btn btn-sm btn-link" (click)="run(c, 'archive')" [disabled]="busy()">Archiver</button>
                }
                <button type="button" class="btn btn-sm btn-link danger" (click)="toDelete.set(c)" [disabled]="busy()">Supprimer</button>
              </div>
            </li>
          }
        </ul>
      }
    </div>

    <app-dialog heading="Arrêter toutes les recherches ?" [open]="confirmStop()" (closed)="confirmStop.set(false)">
      <p>Toutes vos campagnes actives seront mises en pause et les recherches en cours annulées. Vous pourrez les reprendre une par une.</p>
      <div class="row end">
        <button type="button" class="btn" (click)="confirmStop.set(false)">Annuler</button>
        <button type="button" class="btn btn-danger" (click)="emergencyStop()" [disabled]="busy()">Tout arrêter</button>
      </div>
    </app-dialog>

    <app-dialog heading="Supprimer la campagne ?" [open]="!!toDelete()" (closed)="toDelete.set(null)">
      <p>La campagne « {{ toDelete()?.name }} » et son historique seront supprimés définitivement.
        Les offres déjà trouvées restent disponibles. Pour la garder sans qu'elle s'exécute, archivez-la plutôt.</p>
      <div class="row end">
        <button type="button" class="btn" (click)="toDelete.set(null)">Annuler</button>
        <button type="button" class="btn btn-danger" (click)="confirmDelete()" [disabled]="busy()">Supprimer</button>
      </div>
    </app-dialog>
  `,
  styles: `
    .intro { margin-top: -0.5rem; max-width: 60rem; }
    .filters { margin: 1rem 0; align-items: center; }
    .camp-grid { list-style: none; padding: 0; margin: 0; display: grid; gap: 1rem;
      grid-template-columns: repeat(auto-fill, minmax(min(100%, 22rem), 1fr)); }
    .camp { display: flex; flex-direction: column; gap: 0.75rem; margin: 0; }
    .camp.dim { opacity: 0.7; }
    .camp-head { display: flex; gap: 0.75rem; align-items: flex-start; }
    .fam { font-size: 1.6rem; line-height: 1; }
    .camp-title { flex: 1; min-width: 0; }
    .camp-title h2 { font-size: 1.1rem; margin: 0 0 0.15rem; overflow-wrap: anywhere; }
    .camp-title a { color: inherit; text-decoration: none; }
    .camp-title a:hover { text-decoration: underline; }
    .camp-facts { margin: 0; display: grid; gap: 0.3rem; font-size: 0.9rem; }
    .camp-facts div { display: grid; grid-template-columns: 6.5rem 1fr; gap: 0.5rem; }
    .camp-facts dt { color: var(--muted, #667); }
    .camp-facts dd { margin: 0; }
    .camp-facts .flag { vertical-align: -2px; margin-right: 2px; border-radius: 2px; }
    .actions { flex-wrap: wrap; gap: 0.4rem; margin-top: auto; }
    .danger { color: var(--danger); }
    .empty-state { text-align: center; padding: 2.5rem 1rem; }
    .head-actions { gap: 0.5rem; flex-wrap: wrap; }
    .last-run { font-size: 0.85rem; border-left: 3px solid var(--accent-strong); padding: 0.35rem 0.6rem; background: var(--surface-2, #f5f7f8); border-radius: 4px; }
    .last-run.running { border-color: var(--warning, #b26a00); }
    .last-run.failed { border-color: var(--danger); }
    .last-run p { margin: 0.25rem 0 0; }
    .last-run .spinner { margin-left: 0.4rem; vertical-align: middle; }
    .empty-state .big { font-size: 2.5rem; margin: 0; }
  `,
})
export class CampaignListPage implements OnInit, OnDestroy {
  private readonly api = inject(CampaignsService);
  private readonly toasts = inject(ToastService);
  private readonly router = inject(Router);

  protected readonly campaigns = signal<Campaign[]>([]);
  protected readonly loading = signal(true);
  protected readonly busy = signal(false);
  protected readonly showArchived = signal(false);
  protected readonly toDelete = signal<Campaign | null>(null);
  protected readonly confirmStop = signal(false);
  protected readonly execLabels = EXECUTION_STATUS_LABELS;
  private poll: ReturnType<typeof setTimeout> | null = null;
  protected readonly status = signal('');
  protected readonly activeCount = computed(() => this.campaigns().filter((c) => c.status === 'ACTIVE').length);

  protected readonly familyIcons = FAMILY_ICONS;
  protected readonly familyShort = FAMILY_SHORT;
  protected readonly statusLabels = CAMPAIGN_STATUS_LABELS;
  protected readonly modeLabels = CAMPAIGN_MODE_LABELS;
  protected readonly geo = geoSummary;
  protected readonly categories = categoriesSummary;
  protected readonly schedule = scheduleSummary;

  ngOnInit(): void {
    this.load();
  }

  ngOnDestroy(): void {
    if (this.poll) clearTimeout(this.poll);
  }

  protected load(): void {
    this.api.list(this.showArchived()).subscribe({
      next: (list) => {
        this.campaigns.set(list);
        this.loading.set(false);
        // Une recherche tourne : on rafraîchit jusqu'à son résultat.
        if (this.poll) clearTimeout(this.poll);
        const running = list.some((c) => c.lastExecution && ['PENDING', 'RUNNING'].includes(c.lastExecution.status));
        if (running) this.poll = setTimeout(() => this.load(), 3000);
      },
      error: () => this.loading.set(false),
    });
  }

  protected statusClass(s: CampaignStatus): string {
    return { ACTIVE: 'badge-success', PAUSED: 'badge-warning', DRAFT: 'badge-info', ENDED: 'badge-neutral', ARCHIVED: 'badge-neutral' }[s];
  }

  protected run(c: Campaign, action: Action): void {
    this.busy.set(true);
    this.api.action(c.id, action).subscribe({
      next: (updated) => {
        this.busy.set(false);
        const messages: Record<Action, string> = {
          activate: 'Campagne activée',
          pause: 'Campagne mise en pause',
          resume: 'Campagne reprise',
          archive: 'Campagne archivée',
          duplicate: 'Copie créée : vous pouvez la modifier',
        };
        this.toasts.success(messages[action]);
        this.status.set(messages[action]);
        if (action === 'duplicate') {
          void this.router.navigate(['/campaigns', updated.id]);
          return;
        }
        this.load();
      },
      error: () => this.busy.set(false),
    });
  }

  protected search(c: Campaign): void {
    this.busy.set(true);
    this.api.run(c.id).subscribe({
      next: () => {
        this.busy.set(false);
        this.toasts.success('Recherche lancée', 'Les résultats apparaissent ici dans quelques instants.');
        this.status.set('Recherche lancée');
        this.load();
      },
      error: () => this.busy.set(false),
    });
  }

  protected emergencyStop(): void {
    this.busy.set(true);
    this.api.emergencyStop().subscribe({
      next: (r) => {
        this.busy.set(false);
        this.confirmStop.set(false);
        this.toasts.success('Tout est arrêté', `${r.paused} campagne(s) mise(s) en pause.`);
        this.load();
      },
      error: () => this.busy.set(false),
    });
  }

  protected confirmDelete(): void {
    const c = this.toDelete();
    if (!c) return;
    this.busy.set(true);
    this.api.delete(c.id).subscribe({
      next: () => {
        this.busy.set(false);
        this.toDelete.set(null);
        this.toasts.success('Campagne supprimée');
        this.load();
      },
      error: () => this.busy.set(false),
    });
  }
}
