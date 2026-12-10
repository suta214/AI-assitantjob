import { DatePipe } from '@angular/common';
import { Component, computed, DestroyRef, effect, inject, input, OnInit, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DomSanitizer, SafeResourceUrl } from '@angular/platform-browser';
import { RouterLink } from '@angular/router';
import { ApplicationsService } from '../../core/api/applications.service';
import { DocumentsService } from '../../core/api/documents.service';
import { silent } from '../../core/http/context';
import {
  ALL_APPLICATION_STATUSES,
  APPLICATION_STATUS_LABELS,
  CONFIRMATION_LABELS,
  CONFIRMATION_SHORT_LABELS,
  countryName,
  DOCUMENT_LANGUAGE_LABELS,
  DOCUMENT_TYPE_LABELS,
} from '../../core/labels';
import {
  ApplicationDetail,
  ApplicationStatus,
  ApplicationUpdateRequest,
  ConfirmationType,
  DocumentFile,
  Message,
} from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { deepCopy } from '../../core/util';
import { Dialog } from '../../shared/dialog';
import { ScoreBadge } from '../../shared/score-badge';
import { StatusBadge } from '../../shared/status-badge';
import { FollowUpPanel } from './follow-up-panel';
import { MessagesPanel } from './messages-panel';
import { SendPanel } from './send-panel';
import { safeExternalUrl } from '../../shared/external-url';

const POLL_MS = 2000;
const TRANSIENT: ApplicationStatus[] = ['GENERATING', 'SENDING'];
const EDITABLE: ApplicationStatus[] = ['DRAFT', 'PENDING_APPROVAL', 'APPROVED'];
const APPROVABLE: ApplicationStatus[] = ['DRAFT', 'PENDING_APPROVAL'];
const REGENERABLE: ApplicationStatus[] = ['DRAFT', 'PENDING_APPROVAL', 'FAILED'];

function editModel(a: ApplicationDetail): ApplicationUpdateRequest {
  return {
    coverLetter: a.coverLetter ?? '',
    emailSubject: a.emailSubject ?? '',
    emailBody: a.emailBody ?? '',
    answers: deepCopy(a.answers ?? []),
    cvVariant: a.cvVariant ?? '',
    recipient: a.recipient ?? '',
    attachmentIds: (a.attachments ?? []).map((d) => d.id),
  };
}

@Component({
  selector: 'app-application-detail',
  imports: [FormsModule, RouterLink, DatePipe, Dialog, ScoreBadge, StatusBadge, SendPanel, FollowUpPanel, MessagesPanel],
  templateUrl: './application-detail.html',
  styleUrl: './application-detail.css',
})
export class ApplicationDetailPage implements OnInit {
  private readonly api = inject(ApplicationsService);
  private readonly docsApi = inject(DocumentsService);
  private readonly toasts = inject(ToastService);
  private readonly sanitizer = inject(DomSanitizer);
  private readonly destroyRef = inject(DestroyRef);

  /** Paramètre de route `:id`. */
  readonly id = input.required<string>();

  protected readonly app = signal<ApplicationDetail | null>(null);
  protected readonly loading = signal(true);
  protected readonly edit = signal<ApplicationUpdateRequest | null>(null);
  protected readonly dirty = signal(false);
  protected readonly busy = signal('');
  protected readonly liveStatus = signal('');
  protected readonly documents = signal<DocumentFile[]>([]);
  protected readonly confirmations = signal<ReadonlySet<ConfirmationType>>(new Set());
  protected readonly confirmSaveOpen = signal(false);
  protected readonly confirmRegenOpen = signal(false);
  protected notes = '';
  protected interviewLocal = '';
  protected interviewNote = '';
  protected correction: { status: ApplicationStatus; note: string } = { status: 'CLOSED', note: '' };

  private pollTimer: ReturnType<typeof setTimeout> | null = null;

  protected readonly statusLabels = APPLICATION_STATUS_LABELS;
  protected readonly allStatuses = ALL_APPLICATION_STATUSES;
  protected readonly confirmationLabels = CONFIRMATION_LABELS;
  protected readonly confirmationShort = CONFIRMATION_SHORT_LABELS;
  protected readonly docTypeLabels = DOCUMENT_TYPE_LABELS;
  protected readonly country = countryName;
  protected readonly safeUrl = safeExternalUrl;

  protected readonly transient = computed(() => TRANSIENT.includes(this.app()?.status as ApplicationStatus));
  protected readonly editable = computed(() => EDITABLE.includes(this.app()?.status as ApplicationStatus));
  protected readonly regenerable = computed(() => REGENERABLE.includes(this.app()?.status as ApplicationStatus));
  protected readonly isApproved = computed(() => {
    const a = this.app();
    return !!a && a.status === 'APPROVED' && a.approvedVersion === a.contentVersion;
  });
  protected readonly allConfirmed = computed(() => {
    const req = this.app()?.requiredConfirmations ?? [];
    const set = this.confirmations();
    return req.every((c) => set.has(c));
  });
  protected readonly canApprove = computed(() => {
    const a = this.app();
    return (
      !!a &&
      APPROVABLE.includes(a.status) &&
      a.violations.length === 0 &&
      !this.dirty() &&
      this.allConfirmed() &&
      !this.busy()
    );
  });
  protected readonly approveBlockers = computed(() => {
    const a = this.app();
    const reasons: string[] = [];
    if (!a) return reasons;
    if (a.violations.length) reasons.push('corrigez les violations signalées en rouge');
    if (this.dirty()) reasons.push('enregistrez vos modifications');
    if (!this.allConfirmed()) reasons.push('cochez toutes les confirmations requises');
    return reasons;
  });
  protected readonly baseCvPdfUrl = computed<SafeResourceUrl | null>(() => {
    const cv = this.app()?.baseCv;
    if (!cv || cv.mimeType !== 'application/pdf') return null;
    // URL construite localement à partir d'un identifiant encodé : sûre pour un <iframe>.
    return this.sanitizer.bypassSecurityTrustResourceUrl(this.docsApi.downloadUrl(cv.id, true));
  });
  protected readonly attachable = computed(() => this.documents());

  constructor() {
    effect(() => {
      const id = this.id();
      untracked(() => this.load(id));
    });
    this.destroyRef.onDestroy(() => this.stopPolling());
  }

  ngOnInit(): void {
    this.docsApi.list().subscribe({ next: (d) => this.documents.set(d), error: () => undefined });
  }

  private load(id: string, background = false): void {
    if (!background) this.loading.set(true);
    this.api.get(id, background ? silent() : undefined).subscribe({
      next: (a) => this.apply(a),
      error: () => {
        this.loading.set(false);
        if (background) this.schedulePoll();
      },
    });
  }

  /** Applique un nouvel état serveur et (re)programme l'interrogation si l'état est transitoire. */
  protected apply(a: ApplicationDetail): void {
    const previous = this.app();
    this.app.set(a);
    this.loading.set(false);
    if (!this.dirty() || previous?.contentVersion !== a.contentVersion) {
      this.edit.set(editModel(a));
      this.dirty.set(false);
    }
    this.notes = a.notes ?? '';
    this.interviewLocal = a.interviewAt ? toLocalInput(a.interviewAt) : '';
    this.interviewNote = a.interviewNote ?? '';
    if (previous && previous.status !== a.status) {
      this.liveStatus.set(`Statut du dossier : ${APPLICATION_STATUS_LABELS[a.status]}.`);
    }
    if (previous?.contentVersion !== a.contentVersion) {
      this.confirmations.set(new Set());
    }
    if (TRANSIENT.includes(a.status)) {
      if (a.status === 'GENERATING') this.liveStatus.set('Génération du dossier en cours… actualisation automatique.');
      this.schedulePoll();
    } else {
      this.stopPolling();
    }
  }

  private schedulePoll(): void {
    this.stopPolling();
    this.pollTimer = setTimeout(() => {
      this.pollTimer = null;
      const a = this.app();
      if (a) this.load(a.id, true);
    }, POLL_MS);
  }

  private stopPolling(): void {
    if (this.pollTimer) {
      clearTimeout(this.pollTimer);
      this.pollTimer = null;
    }
  }

  protected markDirty(): void {
    if (this.editable() && !this.dirty()) this.dirty.set(true);
  }

  /** CV disponibles (professionnels et académiques), du plus récent au plus ancien. */
  protected readonly cvDocs = computed(() =>
    this.documents().filter((d) => d.type === 'CV' || d.type === 'CV_ACADEMIC'));

  protected selectedCvId(): string {
    const ids = this.edit()?.attachmentIds ?? [];
    return this.cvDocs().find((d) => ids.includes(d.id))?.id ?? '';
  }

  protected cvLabel(d: DocumentFile): string {
    const lang = d.language ? DOCUMENT_LANGUAGE_LABELS[d.language] ?? d.language : 'langue à préciser';
    return `${d.filename} — ${this.docTypeLabels[d.type]}, ${lang}, v${d.version}`;
  }

  /** Remplace le CV joint (un seul CV par candidature) ; les autres pièces jointes sont conservées. */
  protected chooseCv(id: string): void {
    const e = this.edit();
    if (!e || !id) return;
    const cvIds = new Set(this.cvDocs().map((d) => d.id));
    e.attachmentIds = [id, ...e.attachmentIds.filter((x) => !cvIds.has(x))];
    this.dirty.set(true);
  }

  protected hasAttachment(id: string): boolean {
    return this.edit()?.attachmentIds.includes(id) ?? false;
  }

  protected toggleAttachment(id: string, checked: boolean): void {
    const e = this.edit();
    if (!e) return;
    e.attachmentIds = checked ? [...new Set([...e.attachmentIds, id])] : e.attachmentIds.filter((x) => x !== id);
    this.dirty.set(true);
  }

  protected toggleConfirmation(c: ConfirmationType, checked: boolean): void {
    this.confirmations.update((s) => {
      const next = new Set(s);
      if (checked) next.add(c);
      else next.delete(c);
      return next;
    });
  }

  protected requestSave(): void {
    if (this.app()?.status === 'APPROVED') {
      this.confirmSaveOpen.set(true);
    } else {
      this.save();
    }
  }

  protected save(): void {
    const a = this.app();
    const e = this.edit();
    this.confirmSaveOpen.set(false);
    if (!a || !e) return;
    this.busy.set('save');
    this.api.update(a.id, { ...e, recipient: e.recipient?.trim() || null }).subscribe({
      next: (updated) => {
        this.busy.set('');
        this.dirty.set(false);
        this.apply(updated);
        this.edit.set(editModel(updated));
        this.toasts.success('Dossier enregistré', `Version ${updated.contentVersion}. Une nouvelle approbation est nécessaire.`);
      },
      error: () => this.busy.set(''),
    });
  }

  protected discard(): void {
    const a = this.app();
    if (!a) return;
    this.edit.set(editModel(a));
    this.dirty.set(false);
  }

  protected approve(): void {
    const a = this.app();
    if (!a || !this.canApprove()) return;
    this.busy.set('approve');
    this.api.approve(a.id, a.contentVersion, [...this.confirmations()]).subscribe({
      next: (updated) => {
        this.busy.set('');
        this.apply(updated);
        this.toasts.success('Dossier approuvé', 'Vous pouvez maintenant envoyer la candidature.');
      },
      error: () => this.busy.set(''),
    });
  }

  protected regenerate(): void {
    const a = this.app();
    this.confirmRegenOpen.set(false);
    if (!a) return;
    this.busy.set('regen');
    this.api.regenerate(a.id).subscribe({
      next: (updated) => {
        this.busy.set('');
        this.dirty.set(false);
        this.apply(updated);
      },
      error: () => this.busy.set(''),
    });
  }

  protected verify(sent: boolean): void {
    const a = this.app();
    if (!a) return;
    this.busy.set('verify');
    this.api.verify(a.id, sent).subscribe({
      next: (updated) => {
        this.busy.set('');
        this.apply(updated);
        this.toasts.success(sent ? 'Envoi confirmé' : 'Envoi marqué comme non effectué');
      },
      error: () => this.busy.set(''),
    });
  }

  protected saveInterview(clear = false): void {
    const a = this.app();
    if (!a) return;
    const at = clear || !this.interviewLocal ? null : new Date(this.interviewLocal).toISOString();
    this.busy.set('interview');
    this.api.setInterview(a.id, at, clear ? '' : this.interviewNote).subscribe({
      next: (updated) => {
        this.busy.set('');
        this.apply(updated);
        this.toasts.success(at ? 'Entretien enregistré : il apparaît dans vos échéances' : 'Entretien retiré');
      },
      error: () => this.busy.set(''),
    });
  }

  protected saveNotes(): void {
    const a = this.app();
    if (!a) return;
    this.busy.set('notes');
    this.api.updateNotes(a.id, this.notes).subscribe({
      next: (updated) => {
        this.busy.set('');
        this.apply(updated);
        this.toasts.success('Note enregistrée');
      },
      error: () => this.busy.set(''),
    });
  }

  protected correctStatus(): void {
    const a = this.app();
    if (!a) return;
    this.busy.set('status');
    this.api.correctStatus(a.id, this.correction.status, this.correction.note).subscribe({
      next: (updated) => {
        this.busy.set('');
        this.correction = { status: 'CLOSED', note: '' };
        this.apply(updated);
        this.toasts.success('Statut corrigé', APPLICATION_STATUS_LABELS[updated.status]);
      },
      error: () => this.busy.set(''),
    });
  }

  protected onMessageAdded(_msg: Message): void {
    const a = this.app();
    if (a) this.load(a.id, true);
  }

  private static readonly ACTIONS: Record<string, string> = {
    APPLICATION_CREATED: 'Dossier créé',
    APPLICATION_GENERATED: 'Dossier rédigé',
    APPLICATION_GENERATION_FAILED: 'Rédaction impossible',
    APPLICATION_EDITED: 'Dossier modifié',
    APPLICATION_APPROVED: 'Dossier approuvé',
    APPLICATION_SENT: 'Candidature envoyée',
    APPLICATION_SEND_FAILED: 'Envoi échoué',
    APPLICATION_SEND_UNCERTAIN: 'Envoi à vérifier',
    APPLICATION_FOLLOW_UP_SENT: 'Relance envoyée',
    APPLICATION_MESSAGE_RECEIVED: 'Réponse reçue',
    APPLICATION_INTERVIEW_SET: 'Entretien planifié',
    APPLICATION_VERIFIED: 'Envoi vérifié',
    APPLICATION_STATUS_CHANGED: 'Statut modifié',
  };

  protected actionLabel(action: string): string {
    return ApplicationDetailPage.ACTIONS[action] ?? action;
  }

  protected statusLabel(s: ApplicationStatus | '' | null): string {
    return s ? (APPLICATION_STATUS_LABELS[s] ?? s) : '—';
  }
}

/** ISO (UTC) -> valeur d'un champ datetime-local dans le fuseau du navigateur. */
function toLocalInput(iso: string): string {
  const d = new Date(iso);
  const p = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T${p(d.getHours())}:${p(d.getMinutes())}`;
}
