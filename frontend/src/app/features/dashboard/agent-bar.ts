import { DatePipe } from '@angular/common';
import { Component, inject, input, output, signal } from '@angular/core';
import { AgentService } from '../../core/api/agent.service';
import { AGENT_MODE_LABELS, AGENT_STATUS_LABELS } from '../../core/labels';
import { AgentState } from '../../core/models';

/** Bandeau d'état de l'agent avec bouton Suspendre / Reprendre. */
@Component({
  selector: 'app-agent-bar',
  imports: [DatePipe],
  template: `
    @if (state(); as s) {
      <section class="agent-bar" aria-label="État de l'agent">
        <span class="dot dot-{{ s.status }}" aria-hidden="true"></span>
        <div class="info">
          <strong>Agent : {{ statusLabel(s) }}</strong>
          <span class="small">Mode {{ modeLabel(s) }} · envois aujourd'hui {{ s.sentToday }}/{{ s.dailySendQuota }}</span>
        </div>
        <span class="spacer"></span>
        <div class="small runs">
          <span>Dernière exécution : {{ s.lastRun ? (s.lastRun.startedAt | date: 'dd/MM HH:mm') : '—' }}</span>
          <span>Prochaine : {{ s.nextRunAt ? (s.nextRunAt | date: 'dd/MM HH:mm') : '—' }}</span>
        </div>
        @if (s.status === 'ACTIVE') {
          <button type="button" class="btn btn-sm" (click)="pause()" [disabled]="busy()">Suspendre l'agent</button>
        } @else {
          <button type="button" class="btn btn-sm btn-primary" (click)="resume()" [disabled]="busy()">Reprendre l'agent</button>
        }
      </section>
      @if (s.lastError) {
        <div class="alert alert-warning" role="status"><strong>Dernière erreur de l'agent :</strong> {{ s.lastError }}</div>
      }
    }
  `,
  styles: `
    .agent-bar {
      display: flex; flex-wrap: wrap; align-items: center; gap: 0.75rem;
      background: var(--navy); color: #fff; border-radius: var(--radius); padding: 0.75rem 1rem; margin-bottom: 1rem;
    }
    .info { display: flex; flex-direction: column; }
    .runs { display: flex; flex-direction: column; color: #dce3ec; }
    .small { color: #dce3ec; }
    .dot { width: 0.85rem; height: 0.85rem; border-radius: 50%; background: #9aa5b4; border: 2px solid #fff; }
    .dot-ACTIVE { background: #3ccf7e; }
    .dot-PAUSED { background: #f0b429; }
    .dot-STOPPED { background: #e55353; }
  `,
})
export class AgentBar {
  private readonly api = inject(AgentService);
  readonly state = input<AgentState | null>(null);
  readonly changed = output<AgentState>();
  protected readonly busy = signal(false);

  protected statusLabel(s: AgentState): string {
    return AGENT_STATUS_LABELS[s.status] ?? s.status;
  }

  protected modeLabel(s: AgentState): string {
    return AGENT_MODE_LABELS[s.mode] ?? s.mode;
  }

  protected pause(): void {
    this.busy.set(true);
    this.api.pause().subscribe({
      next: (st) => {
        this.busy.set(false);
        this.changed.emit(st);
      },
      error: () => this.busy.set(false),
    });
  }

  protected resume(): void {
    this.busy.set(true);
    this.api.resume().subscribe({
      next: (st) => {
        this.busy.set(false);
        this.changed.emit(st);
      },
      error: () => this.busy.set(false),
    });
  }
}
