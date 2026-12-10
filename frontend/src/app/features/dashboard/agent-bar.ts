import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { CampaignsService } from '../../core/api/campaigns.service';
import { EXECUTION_STATUS_LABELS } from '../../core/campaign-labels';
import { Campaign, CampaignExecution } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { Dialog } from '../../shared/dialog';
import { ZonedDatePipe } from '../../shared/zoned-date.pipe';

/**
 * Bandeau d'état de la recherche automatique, calculé sur les vraies campagnes de l'utilisateur :
 * campagnes actives, prochaine et dernière recherche, arrêt d'urgence.
 */
@Component({
  selector: 'app-agent-bar',
  imports: [DatePipe, RouterLink, Dialog, ZonedDatePipe],
  template: `
    @if (campaigns(); as list) {
      <section class="agent-bar" aria-label="État de la recherche automatique">
        <span class="dot" [class.on]="activeCount() > 0" aria-hidden="true"></span>
        <div class="info">
          <strong>
            @if (activeCount() > 0) {
              Recherche automatique : {{ activeCount() }} campagne(s) active(s)
            } @else if (list.length > 0) {
              Recherche automatique : aucune campagne active
            } @else {
              Recherche automatique : aucune campagne
            }
          </strong>
          <span class="small">
            @if (last(); as e) {
              Dernière recherche {{ e.startedAt | date: 'EEE d MMM, HH:mm' }} — {{ statusLabels[e.status] }}
              @if (e.status === 'SUCCEEDED') { · {{ e.newCount }} nouvelle(s) offre(s) }
            } @else {
              Aucune recherche effectuée pour l'instant
            }
          </span>
        </div>
        <span class="spacer"></span>
        <span class="small runs">Prochaine recherche : {{ next()?.nextRunAt | zonedDate: next()?.schedule?.timezone }}</span>
        <a class="btn btn-sm btn-light" routerLink="/campaigns">{{ list.length ? 'Mes campagnes' : '+ Créer une campagne' }}</a>
        @if (activeCount() > 0 || running()) {
          <button type="button" class="btn btn-sm btn-danger" (click)="confirmStop.set(true)">⛔ Tout arrêter</button>
        }
      </section>
    }

    <app-dialog heading="Arrêter toutes les recherches ?" [open]="confirmStop()" (closed)="confirmStop.set(false)">
      <p>Toutes vos campagnes actives seront mises en pause et les recherches en cours annulées. Vous pourrez les reprendre une par une.</p>
      <div class="row end">
        <button type="button" class="btn" (click)="confirmStop.set(false)">Annuler</button>
        <button type="button" class="btn btn-danger" (click)="stop()" [disabled]="busy()">Tout arrêter</button>
      </div>
    </app-dialog>
  `,
  styles: `
    .agent-bar {
      display: flex; flex-wrap: wrap; align-items: center; gap: 0.75rem 1rem;
      background: var(--majorelle-soft); color: var(--ink); border: 1px solid #d8d6ef;
      border-radius: var(--radius-lg); padding: 0.85rem 1.1rem; margin-bottom: 1rem;
    }
    .info { display: flex; flex-direction: column; }
    .runs, .small { color: var(--muted); }
    /* Pastille d'état : grise à l'arrêt, verte avec un halo quand des campagnes sont actives */
    .dot { width: 0.8rem; height: 0.8rem; border-radius: 50%; background: #a9a6c4; flex: none; }
    .dot.on { background: var(--mint); box-shadow: 0 0 0 4px rgba(11, 122, 87, 0.18); }
    .btn-light { background: #fff; border-color: var(--border-strong); color: var(--ink); }
  `,
})
export class AgentBar implements OnInit {
  private readonly api = inject(CampaignsService);
  private readonly toasts = inject(ToastService);
  protected readonly campaigns = signal<Campaign[] | null>(null);
  protected readonly confirmStop = signal(false);
  protected readonly busy = signal(false);
  protected readonly statusLabels = EXECUTION_STATUS_LABELS;

  protected readonly activeCount = computed(() => (this.campaigns() ?? []).filter((c) => c.status === 'ACTIVE').length);
  protected readonly running = computed(() =>
    (this.campaigns() ?? []).some((c) => c.lastExecution?.status === 'RUNNING' || c.lastExecution?.status === 'PENDING'),
  );
  protected readonly next = computed(() => {
    const due = (this.campaigns() ?? []).filter((c) => c.status === 'ACTIVE' && c.nextRunAt);
    return due.sort((a, b) => a.nextRunAt!.localeCompare(b.nextRunAt!))[0] ?? null;
  });
  protected readonly last = computed<CampaignExecution | null>(() => {
    const execs = (this.campaigns() ?? []).map((c) => c.lastExecution).filter((e): e is CampaignExecution => !!e);
    return execs.sort((a, b) => b.startedAt.localeCompare(a.startedAt))[0] ?? null;
  });

  ngOnInit(): void {
    this.load();
  }

  private load(): void {
    this.api.list().subscribe({ next: (c) => this.campaigns.set(c), error: () => this.campaigns.set([]) });
  }

  protected stop(): void {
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
}
