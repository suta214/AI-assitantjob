import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ApplicationsService } from '../../core/api/applications.service';
import { AgendaItem, AgendaType } from '../../core/models';

interface AgendaGroup {
  key: string;
  label: string;
  items: AgendaItem[];
}

const TYPE_LABELS: Record<AgendaType, string> = {
  INTERVIEW: 'Entretien',
  DEADLINE: 'Date limite',
  FOLLOW_UP: 'Relance',
};

/** Échéances : entretiens, dates limites des opportunités suivies et relances conseillées. */
@Component({
  selector: 'app-agenda-page',
  imports: [DatePipe, RouterLink],
  template: `
    <div class="page">
      <div class="page-header">
        <h1>Échéances</h1>
      </div>
      <p class="muted intro">
        Vos entretiens, les dates limites des opportunités sauvegardées ou en préparation, et les relances à faire.
        Un rappel arrive aussi dans vos notifications : 24 h avant un entretien, 3 jours avant une date limite.
      </p>

      @if (loading()) {
        <p role="status" class="muted"><span class="spinner" aria-hidden="true"></span> Chargement…</p>
      } @else if (!items().length) {
        <section class="card empty">
          <h2>Rien à l'horizon</h2>
          <p>
            Ajoutez une date d'entretien depuis une candidature, ou sauvegardez une opportunité qui a une date limite :
            elle apparaîtra ici.
          </p>
          <a class="btn btn-primary" routerLink="/jobs">Voir les opportunités</a>
        </section>
      } @else {
        @for (g of groups(); track g.key) {
          @if (g.items.length) {
            <section class="group" [attr.aria-labelledby]="'g-' + g.key">
              <h2 [id]="'g-' + g.key">{{ g.label }} <span class="count">{{ g.items.length }}</span></h2>
              <ul class="list-plain">
                @for (it of g.items; track $index) {
                  <li class="card item" [class.overdue]="it.overdue" [attr.data-type]="it.type">
                    <time class="when" [attr.datetime]="it.at">
                      <span class="day">{{ it.at | date: 'd' }}</span>
                      <span class="month">{{ it.at | date: 'MMM' }}</span>
                    </time>
                    <div class="what">
                      <span class="badge" [class.badge-success]="it.type === 'INTERVIEW'"
                        [class.badge-warning]="it.type === 'DEADLINE'" [class.badge-neutral]="it.type === 'FOLLOW_UP'">
                        {{ typeLabels[it.type] }}
                      </span>
                      <a [routerLink]="it.link" class="title">{{ it.title }}</a>
                      @if (it.detail) {
                        <span class="small muted">{{ it.detail }}</span>
                      }
                    </div>
                    <span class="small time">
                      {{ it.type === 'INTERVIEW' ? (it.at | date: 'EEEE d MMMM, HH:mm') : (it.at | date: 'EEEE d MMMM') }}
                    </span>
                  </li>
                }
              </ul>
            </section>
          }
        }
      }
    </div>
  `,
  styles: `
    .intro { max-width: 70ch; margin-top: -0.5rem; }
    .group { margin-top: 1.5rem; }
    .group h2 { font-size: 1.1rem; display: flex; align-items: center; gap: 0.5rem; }
    .count { font-family: var(--font); font-size: 0.8rem; background: var(--majorelle-soft); color: var(--majorelle);
      border-radius: 999px; padding: 0.1rem 0.55rem; }
    .item { display: grid; grid-template-columns: auto 1fr auto; gap: 1rem; align-items: center; padding: 0.9rem 1.1rem;
      margin-bottom: 0.6rem; border-left: 4px solid var(--majorelle); }
    .item[data-type='DEADLINE'] { border-left-color: var(--saffron); }
    .item[data-type='FOLLOW_UP'] { border-left-color: #9a97c9; }
    .item.overdue { border-left-color: var(--pomegranate); }
    .when { display: grid; justify-items: center; min-width: 3.2rem; padding: 0.35rem 0.5rem; border-radius: var(--radius);
      background: var(--majorelle-soft); color: var(--ink); line-height: 1.05; }
    .day { font-family: var(--font-display); font-size: 1.45rem; font-weight: 700; }
    .month { font-size: 0.75rem; text-transform: lowercase; }
    .what { display: flex; flex-direction: column; gap: 0.2rem; align-items: flex-start; min-width: 0; }
    .title { font-weight: 600; }
    .time { text-align: right; color: var(--muted, #5b5880); }
    .empty { max-width: 60ch; }
    @media (max-width: 640px) {
      .item { grid-template-columns: auto 1fr; }
      .time { grid-column: 2; text-align: left; }
    }
  `,
})
export class AgendaPage implements OnInit {
  private readonly api = inject(ApplicationsService);
  protected readonly items = signal<AgendaItem[]>([]);
  protected readonly loading = signal(true);
  protected readonly typeLabels = TYPE_LABELS;

  protected readonly groups = computed<AgendaGroup[]>(() => {
    const now = new Date();
    const endOfWeek = new Date(now.getFullYear(), now.getMonth(), now.getDate() + 7).getTime();
    const g: AgendaGroup[] = [
      { key: 'late', label: 'À traiter maintenant', items: [] },
      { key: 'week', label: 'Dans les 7 prochains jours', items: [] },
      { key: 'later', label: 'Plus tard', items: [] },
    ];
    for (const it of this.items()) {
      const t = new Date(it.at).getTime();
      if (it.overdue || t < now.getTime()) g[0].items.push(it);
      else if (t < endOfWeek) g[1].items.push(it);
      else g[2].items.push(it);
    }
    return g;
  });

  ngOnInit(): void {
    this.api.agenda().subscribe({
      next: (list) => {
        this.items.set(list);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }
}
