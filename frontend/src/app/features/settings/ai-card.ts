import { HttpClient } from '@angular/common/http';
import { Component, inject, OnInit, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { AuthStore } from '../../core/auth.store';
import { ToastService } from '../../core/toast.service';

export interface AiStatus {
  provider: string;
  model: string;
  active: boolean;
  paid: boolean;
  personalDataAllowed: boolean;
  aiConsent: boolean;
  dailyLimit: number;
  callsToday: number;
  monthlyBudgetUsd?: number | null;
  spentThisMonthUsd?: number | null;
  notice: string | null;
}

interface AiTest {
  provider: string;
  model: string;
  fallback: boolean;
  notice: string | null;
  inputTokens: number;
  outputTokens: number;
  sample: string;
}

export const AI_PROVIDER_LABELS: Record<string, string> = {
  template: 'Aucune IA (modèles de texte)',
  gemini: 'Google Gemini',
  anthropic: 'Anthropic Claude',
  openai: 'OpenAI',
  ollama: 'Ollama (serveur local)',
};

/** État du fournisseur IA : confidentialité, quotas, plafond de dépense, test réservé à l'administrateur. */
@Component({
  selector: 'app-ai-card',
  imports: [DecimalPipe],
  template: `
    <section class="card" aria-labelledby="ai-title">
      <h2 id="ai-title">Intelligence artificielle</h2>
      @if (status(); as s) {
        <dl class="meta">
          <dt>Fournisseur</dt>
          <dd>
            {{ labels[s.provider] ?? s.provider }}
            @if (s.active) { · <code>{{ s.model }}</code> }
          </dd>
          <dt>Vos données personnelles</dt>
          <dd>
            @if (!s.active) {
              Rien n'est envoyé à l'extérieur : lettres et messages sont rédigés sur votre serveur, à partir de modèles.
            } @else if (s.personalDataAllowed) {
              Votre profil (éléments confirmés uniquement) peut être transmis à ce fournisseur pour rédiger vos dossiers,
              si vous y avez consenti. Vos documents (CV, diplômes, relevés) ne sont jamais envoyés.
            } @else {
              Jamais transmises : ce fournisseur ne reçoit que des textes publics (offres, pages d'établissements).
              Vos lettres sont rédigées à partir de modèles.
            }
          </dd>
          <dt>Consentement IA</dt>
          <dd>
            @if (s.aiConsent) { <span class="badge badge-success">Donné</span> }
            @else { <span class="badge">Non donné</span> <span class="small muted">(modifiable dans Compte et confidentialité)</span> }
          </dd>
          @if (s.active) {
            <dt>Appels aujourd'hui</dt>
            <dd>{{ s.callsToday }} / {{ s.dailyLimit }}</dd>
          }
          @if (s.monthlyBudgetUsd != null) {
            <dt>Dépense estimée ce mois</dt>
            <dd>{{ s.spentThisMonthUsd | number: '1.2-4' }} $ sur un plafond de {{ s.monthlyBudgetUsd | number: '1.0-2' }} $</dd>
          } @else if (s.spentThisMonthUsd != null && s.active) {
            <dt>Dépense estimée ce mois</dt>
            <dd>{{ s.spentThisMonthUsd | number: '1.2-4' }} $ (fournisseur gratuit ou local)</dd>
          }
        </dl>
        @if (s.active && s.notice) {
          <p class="alert alert-warning mt-1" role="status"><strong>Actuellement, l'IA n'est pas utilisée :</strong> {{ s.notice }}.
            Les textes sont rédigés à partir de modèles.</p>
        }
        @if (!s.active) {
          <p class="muted small mt-1">Pour activer un fournisseur (Gemini, Claude, OpenAI ou Ollama), l'administrateur
            renseigne sa clé, son modèle et un plafond de dépense dans le fichier <code>.env</code> du serveur. Aucun service
            payant n'est utilisé sans plafond explicite.</p>
        }
        @if (isAdmin() && s.active) {
          <div class="row mt-1">
            <button type="button" class="btn" (click)="test()" [disabled]="testing()">
              @if (testing()) { <span class="spinner" aria-hidden="true"></span> }
              Tester la connexion (données fictives)
            </button>
          </div>
          @if (testResult(); as t) {
            <p class="small mt-1" role="status">
              @if (t.fallback) { ⚠️ {{ t.notice }} }
              @else { ✅ {{ labels[t.provider] ?? t.provider }} a répondu ({{ t.model }}, {{ t.inputTokens + t.outputTokens }} jetons) : « {{ t.sample }} » }
            </p>
          }
        }
      } @else {
        <p class="muted">Chargement…</p>
      }
    </section>
  `,
})
export class AiCard implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly toasts = inject(ToastService);
  protected readonly isAdmin = inject(AuthStore).isAdmin;
  protected readonly status = signal<AiStatus | null>(null);
  protected readonly testing = signal(false);
  protected readonly testResult = signal<AiTest | null>(null);
  protected readonly labels = AI_PROVIDER_LABELS;

  ngOnInit(): void {
    this.load();
  }

  private load(): void {
    this.http.get<AiStatus>('/api/ai/status').subscribe({ next: (s) => this.status.set(s), error: () => undefined });
  }

  protected test(): void {
    this.testing.set(true);
    this.http.post<AiTest>('/api/admin/ai/test', {}).subscribe({
      next: (t) => {
        this.testing.set(false);
        this.testResult.set(t);
        if (!t.fallback) this.toasts.success('IA opérationnelle', `${this.labels[t.provider] ?? t.provider} a répondu.`);
        this.load();
      },
      error: () => this.testing.set(false),
    });
  }
}
