import { HttpClient } from '@angular/common/http';
import { Component, ElementRef, inject, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { CampaignsService, newCampaign } from '../../core/api/campaigns.service';
import { FAMILY_SHORT } from '../../core/campaign-labels';
import { countryName } from '../../core/geo';
import { OpportunityFamily } from '../../core/models';
import { ToastService } from '../../core/toast.service';

interface ChatLink {
  label: string;
  path: string;
}
interface CampaignDraft {
  name: string;
  family: OpportunityFamily;
  countries: string[];
  titles: string[];
  keywords: string[];
}
interface ChatResponse {
  reply: string;
  links: ChatLink[];
  campaignDraft: CampaignDraft | null;
  mode: 'AI' | 'GUIDED';
  notice: string | null;
}
interface Bubble {
  role: 'user' | 'assistant';
  content: string;
  links?: ChatLink[];
  draft?: CampaignDraft | null;
  mode?: 'AI' | 'GUIDED';
  notice?: string | null;
  created?: boolean;
}

const SUGGESTIONS = [
  'Où en sont mes candidatures ?',
  'Mes meilleures opportunités',
  'Mes prochaines échéances',
  'Crée une campagne master en Allemagne',
];

/** Assistant conversationnel (bouton flottant). Il propose ; l'utilisatrice décide. */
@Component({
  selector: 'app-assistant-chat',
  imports: [FormsModule, RouterLink],
  template: `
    @if (open()) {
      <section class="panel" role="dialog" aria-labelledby="as-title" aria-modal="false">
        <header>
          <div>
            <h2 id="as-title">Assistant</h2>
            <p class="sub">Répond à partir de vos données. Ne crée rien sans votre accord.</p>
          </div>
          <button type="button" class="close" (click)="open.set(false)" aria-label="Fermer l'assistant">×</button>
        </header>
        <div class="log" #log aria-live="polite">
          @if (!bubbles().length) {
            <p class="hello">Bonjour ! Posez-moi une question sur vos opportunités, vos candidatures ou vos échéances, ou demandez-moi de préparer une campagne.</p>
            <div class="chips">
              @for (s of suggestions; track s) {
                <button type="button" class="chip" (click)="ask(s)">{{ s }}</button>
              }
            </div>
          }
          @for (b of bubbles(); track $index) {
            <div class="bubble" [class.me]="b.role === 'user'">
              <p>{{ b.content }}</p>
              @if (b.links?.length) {
                <div class="links">
                  @for (l of b.links; track l.path) {
                    <a [routerLink]="l.path" (click)="open.set(false)">{{ l.label }}</a>
                  }
                </div>
              }
              @if (b.draft; as d) {
                <div class="draft">
                  <strong>{{ d.name }}</strong>
                  <span>{{ familyShort[d.family] }} · {{ d.countries.length ? countryList(d.countries) : 'pays à choisir' }}</span>
                  @if (d.titles.length) {
                    <span class="muted">{{ d.titles.join(', ') }}</span>
                  }
                  @if (b.created) {
                    <span class="ok">Campagne créée en brouillon : relisez-la puis activez-la.</span>
                  } @else {
                    <button type="button" class="btn btn-primary btn-sm" (click)="createCampaign(b)" [disabled]="busy()">
                      Créer cette campagne
                    </button>
                  }
                </div>
              }
              @if (b.role === 'assistant' && (b.mode === 'GUIDED' || b.notice)) {
                <span class="mode">{{ b.notice ? b.notice : 'Réponse guidée (sans IA)' }}</span>
              }
            </div>
          }
          @if (busy()) {
            <div class="bubble typing" role="status"><span class="spinner" aria-hidden="true"></span> L'assistant réfléchit…</div>
          }
        </div>
        <form (ngSubmit)="send()">
          <label for="as-input" class="visually-hidden">Votre message</label>
          <input id="as-input" name="q" type="text" [(ngModel)]="draft" maxlength="2000" autocomplete="off"
            placeholder="Écrivez votre question…" />
          <button type="submit" class="btn btn-primary" [disabled]="busy() || !draft.trim()">Envoyer</button>
        </form>
      </section>
    }
    <button type="button" class="fab" (click)="toggle()" [attr.aria-expanded]="open()" aria-controls="as-title"
      [attr.aria-label]="open() ? 'Fermer l\\'assistant' : 'Ouvrir l\\'assistant'">
      <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 5h16v11H9l-5 4z" /><path d="M8.5 10.5h.01M12 10.5h.01M15.5 10.5h.01" /></svg>
      <span>Assistant</span>
    </button>
  `,
  styles: `
    :host { position: fixed; right: 1.25rem; bottom: 1.25rem; z-index: 40; display: flex; flex-direction: column; align-items: flex-end; gap: 0.75rem; }
    .fab { display: inline-flex; align-items: center; gap: 0.5rem; border: 0; cursor: pointer; padding: 0.7rem 1.1rem 0.7rem 0.9rem;
      border-radius: 999px; background: var(--majorelle); color: #fff; font: 600 0.95rem var(--font);
      box-shadow: 0 10px 24px rgba(31, 26, 77, 0.28); }
    .fab:hover { background: var(--majorelle-deep); }
    .fab:focus-visible { outline: 3px solid var(--saffron); outline-offset: 2px; }
    .fab svg { width: 1.35rem; height: 1.35rem; fill: none; stroke: var(--saffron); stroke-width: 2; stroke-linecap: round; stroke-linejoin: round; }
    .panel { width: min(400px, calc(100vw - 2rem)); height: min(600px, calc(100vh - 7rem)); display: flex; flex-direction: column;
      background: #fff; border-radius: var(--radius-lg); border: 1px solid #dcdaf0; box-shadow: 0 18px 44px rgba(31, 26, 77, 0.25); overflow: hidden; }
    header { display: flex; justify-content: space-between; align-items: flex-start; gap: 0.5rem; padding: 0.9rem 1rem;
      background: var(--majorelle); background-image: var(--zellige); color: #fff; }
    header h2 { margin: 0; font-size: 1.1rem; color: #fff; }
    .sub { margin: 0.15rem 0 0; font-size: 0.78rem; opacity: 0.85; }
    .close { background: transparent; border: 0; color: #fff; font-size: 1.5rem; line-height: 1; cursor: pointer; padding: 0 0.25rem; }
    .log { flex: 1; overflow-y: auto; padding: 1rem; display: flex; flex-direction: column; gap: 0.6rem; background: var(--plaster); }
    .hello { margin: 0; color: var(--ink); }
    .chips { display: flex; flex-wrap: wrap; gap: 0.4rem; }
    .chip { border: 1px solid #cfcdea; background: #fff; color: var(--majorelle); border-radius: 999px; padding: 0.35rem 0.75rem;
      font: 500 0.82rem var(--font); cursor: pointer; }
    .chip:hover { background: var(--majorelle-soft); }
    .bubble { max-width: 88%; align-self: flex-start; background: #fff; border: 1px solid #e3e1f3; border-radius: 14px 14px 14px 4px;
      padding: 0.6rem 0.8rem; font-size: 0.9rem; }
    .bubble p { margin: 0; white-space: pre-line; }
    .bubble.me { align-self: flex-end; background: var(--majorelle); color: #fff; border-color: var(--majorelle); border-radius: 14px 14px 4px 14px; }
    .links { display: flex; flex-wrap: wrap; gap: 0.35rem; margin-top: 0.5rem; }
    .links a { font-size: 0.8rem; font-weight: 600; background: var(--majorelle-soft); border-radius: 999px; padding: 0.2rem 0.6rem; text-decoration: none; }
    .draft { display: grid; gap: 0.25rem; margin-top: 0.6rem; padding: 0.6rem; border-radius: var(--radius); border: 1px dashed var(--saffron);
      background: #fffaf0; font-size: 0.85rem; }
    .draft .btn { justify-self: start; margin-top: 0.25rem; }
    .ok { color: var(--mint); font-weight: 600; }
    .mode { display: block; margin-top: 0.35rem; font-size: 0.72rem; color: #6b6890; }
    .typing { color: #6b6890; }
    form { display: flex; gap: 0.5rem; padding: 0.7rem; border-top: 1px solid #e6e4f4; background: #fff; }
    form input { flex: 1; min-width: 0; }
    @media (max-width: 640px) { :host { right: 0.75rem; bottom: 0.75rem; } .fab span { display: none; } .fab { padding: 0.8rem; } }
  `,
})
export class AssistantChat {
  private readonly http = inject(HttpClient);
  private readonly campaigns = inject(CampaignsService);
  private readonly router = inject(Router);
  private readonly toasts = inject(ToastService);
  private readonly logEl = viewChild<ElementRef<HTMLElement>>('log');

  protected readonly open = signal(false);
  protected readonly busy = signal(false);
  protected readonly bubbles = signal<Bubble[]>([]);
  protected readonly suggestions = SUGGESTIONS;
  protected readonly familyShort = FAMILY_SHORT;
  protected draft = '';

  protected toggle(): void {
    this.open.update((o) => !o);
    if (this.open()) setTimeout(() => document.getElementById('as-input')?.focus());
  }

  protected countryList(codes: string[]): string {
    return codes.map((c) => countryName(c)).join(', ');
  }

  protected ask(q: string): void {
    this.draft = q;
    this.send();
  }

  protected send(): void {
    const text = this.draft.trim();
    if (!text || this.busy()) return;
    this.draft = '';
    this.bubbles.update((b) => [...b, { role: 'user', content: text }]);
    this.busy.set(true);
    this.scroll();
    const messages = this.bubbles().slice(-12).map((b) => ({ role: b.role, content: b.content.slice(0, 2000) }));
    this.http.post<ChatResponse>('/api/assistant/chat', { messages }).subscribe({
      next: (r) => {
        this.busy.set(false);
        this.bubbles.update((b) => [
          ...b,
          { role: 'assistant', content: r.reply, links: r.links, draft: r.campaignDraft, mode: r.mode, notice: r.notice },
        ]);
        this.scroll();
      },
      error: () => {
        this.busy.set(false);
        this.bubbles.update((b) => [...b, { role: 'assistant', content: "Je n'ai pas pu répondre. Réessayez dans un instant." }]);
        this.scroll();
      },
    });
  }

  /** Création sur confirmation explicite : la campagne est créée en brouillon, à relire avant activation. */
  protected createCampaign(b: Bubble): void {
    const d = b.draft;
    if (!d) return;
    const req = newCampaign(d.family);
    req.name = d.name;
    req.criteria.geo.countries = d.countries;
    req.criteria.titles = d.titles;
    req.criteria.domains = d.keywords;
    req.schedule.timezone = Intl.DateTimeFormat().resolvedOptions().timeZone || req.schedule.timezone;
    this.busy.set(true);
    this.campaigns.create(req).subscribe({
      next: (c) => {
        this.busy.set(false);
        b.created = true;
        this.bubbles.update((list) => [...list]);
        this.toasts.success('Campagne créée : relisez-la puis activez-la');
        this.open.set(false);
        void this.router.navigate(['/campaigns', c.id]);
      },
      error: () => this.busy.set(false),
    });
  }

  private scroll(): void {
    setTimeout(() => {
      const el = this.logEl()?.nativeElement;
      if (el) el.scrollTop = el.scrollHeight;
    });
  }
}
