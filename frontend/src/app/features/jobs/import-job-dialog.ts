import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, input, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Observable, of } from 'rxjs';
import { map } from 'rxjs/operators';
import { JobsService } from '../../core/api/jobs.service';
import { CONTRACT_TYPE_LABELS, REMOTE_TYPE_LABELS } from '../../core/labels';
import { ContractType, JobDetail, JobPreview, RemoteType } from '../../core/models';
import { CountryPicker } from '../../shared/country-picker';
import { Dialog } from '../../shared/dialog';

@Component({
  selector: 'app-import-job-dialog',
  imports: [ReactiveFormsModule, Dialog, CountryPicker],
  template: `
    <app-dialog heading="Importer une offre" [open]="open()" (closed)="cancel()">
      <p class="muted small">
        Collez le lien de l'annonce : l'application lit la page et remplit les champs. Vous pouvez relire et corriger avant
        d'importer. Si le site ne se laisse pas lire, complétez l'intitulé et la description vous-même.
      </p>
      <form [formGroup]="form" (ngSubmit)="submit()" novalidate>
        <div class="form-grid">
          <div class="field full">
            <label for="imp-url">Lien de l'offre (URL)</label>
            <div class="url-row">
              <input id="imp-url" type="url" formControlName="url" required [attr.aria-invalid]="bad('url')"
                aria-describedby="imp-url-err" placeholder="https://…" />
              <button type="button" class="btn" (click)="readPage()" [disabled]="busy()">
                @if (busy() === 'read') {
                  <span class="spinner" aria-hidden="true"></span>
                }
                Lire l'annonce
              </button>
            </div>
            @if (bad('url')) {
              <span id="imp-url-err" class="field-error">Une URL valide commençant par http(s):// est requise.</span>
            }
          </div>
          @if (readError()) {
            <p class="alert alert-warning full" role="alert">{{ readError() }}</p>
          }
          @if (readInfo(); as info) {
            <div class="alert alert-info full" role="status">
              <strong>{{ info.title }}</strong>
              @for (w of info.warnings; track w) {
                <div class="small">{{ w }}</div>
              }
            </div>
          }
          <div class="field">
            <label for="imp-title">Intitulé du poste</label>
            <input id="imp-title" type="text" formControlName="title" [attr.aria-invalid]="bad('title')" />
            @if (bad('title')) {
              <span class="field-error">L'intitulé est requis (lisez l'annonce ou saisissez-le).</span>
            }
          </div>
          <div class="field">
            <label for="imp-company">Entreprise <span class="muted small">(facultatif)</span></label>
            <input id="imp-company" type="text" formControlName="company" />
          </div>
          <div class="field">
            <label for="imp-location">Lieu <span class="muted small">(facultatif)</span></label>
            <input id="imp-location" type="text" formControlName="location" />
          </div>
          <div class="field">
            <label for="imp-country">Pays <span class="muted small">(facultatif)</span></label>
            <app-country-picker inputId="imp-country" [allowEmpty]="true" [value]="country()" (valueChange)="country.set($event)" />
          </div>
          <div class="field">
            <label for="imp-contract">Type de contrat</label>
            <select id="imp-contract" formControlName="contractType">
              <option [ngValue]="null">Non précisé</option>
              @for (c of contracts; track c[0]) {
                <option [ngValue]="c[0]">{{ c[1] }}</option>
              }
            </select>
          </div>
          <div class="field">
            <label for="imp-remote">Télétravail</label>
            <select id="imp-remote" formControlName="remoteType">
              <option [ngValue]="null">Non précisé</option>
              @for (r of remotes; track r[0]) {
                <option [ngValue]="r[0]">{{ r[1] }}</option>
              }
            </select>
          </div>
          <div class="field full">
            <label for="imp-recipient">E-mail du recruteur (facultatif)</label>
            <input id="imp-recipient" type="email" formControlName="recipientEmail" [attr.aria-invalid]="bad('recipientEmail')" />
            @if (bad('recipientEmail')) {
              <span class="field-error">Adresse e-mail invalide.</span>
            }
          </div>
          <div class="field full">
            <label for="imp-desc">Description de l'offre</label>
            <textarea id="imp-desc" rows="8" formControlName="description" [attr.aria-invalid]="bad('description')"></textarea>
            @if (bad('description')) {
              <span class="field-error">La description est requise (lisez l'annonce ou collez son texte).</span>
            }
          </div>
        </div>
        <div class="row end">
          <button type="button" class="btn" (click)="cancel()">Annuler</button>
          <button type="submit" class="btn btn-primary" [disabled]="busy()">
            @if (busy() === 'import') {
              <span class="spinner" aria-hidden="true"></span>
            }
            Importer
          </button>
        </div>
      </form>
    </app-dialog>
  `,
  styles: `
    .url-row { display: flex; gap: 0.5rem; }
    .url-row input { flex: 1; min-width: 0; }
    .url-row .btn { white-space: nowrap; }
    .full { grid-column: 1 / -1; margin: 0; }
  `,
})
export class ImportJobDialog {
  private readonly api = inject(JobsService);
  readonly open = input(false);
  readonly closed = output<void>();
  readonly imported = output<JobDetail>();

  protected readonly contracts = Object.entries(CONTRACT_TYPE_LABELS) as [ContractType, string][];
  protected readonly remotes = Object.entries(REMOTE_TYPE_LABELS) as [RemoteType, string][];
  protected readonly busy = signal<'' | 'read' | 'import'>('');
  protected readonly submitted = signal(false);
  protected readonly country = signal<string | null>(null);
  protected readonly readError = signal('');
  protected readonly readInfo = signal<{ title: string; warnings: string[] } | null>(null);
  /** Lien déjà lu : évite de relire la même page à l'import. */
  private lastReadUrl = '';

  protected readonly form = inject(FormBuilder).group({
    url: ['', [Validators.required, Validators.pattern(/^https?:\/\/.+/i)]],
    title: ['', Validators.required],
    company: [''],
    location: [''],
    description: ['', Validators.required],
    recipientEmail: ['', Validators.email],
    contractType: [null as ContractType | null],
    remoteType: [null as RemoteType | null],
  });

  protected bad(name: keyof typeof this.form.controls): true | null {
    const c = this.form.controls[name];
    return c.invalid && (c.touched || this.submitted()) ? true : null;
  }

  /** Bouton « Lire l'annonce ». */
  protected readPage(): void {
    const url = this.form.controls.url;
    url.markAsTouched();
    if (url.invalid) return;
    this.busy.set('read');
    this.fetchPreview().subscribe(() => this.busy.set(''));
  }

  /**
   * Lit la page et remplit uniquement les champs encore vides (ce que vous avez saisi est conservé).
   * Renvoie true si la lecture a réussi.
   */
  private fetchPreview(): Observable<boolean> {
    const url = (this.form.controls.url.value ?? '').trim();
    this.readError.set('');
    this.readInfo.set(null);
    return new Observable<boolean>((sub) => {
      this.api.preview(url).subscribe({
        next: (p) => {
          this.lastReadUrl = url;
          this.apply(p);
          sub.next(true);
          sub.complete();
        },
        error: (e: HttpErrorResponse) => {
          this.readError.set(
            e.error?.detail ??
              (e.status === 0 ? 'Serveur injoignable.' : "Impossible de lire cette annonce. Complétez l'intitulé et la description vous-même."),
          );
          sub.next(false);
          sub.complete();
        },
      });
    });
  }

  private apply(p: JobPreview): void {
    const c = this.form.controls;
    const fill = (ctrl: { value: string | null; setValue: (v: string) => void }, v: string | null) => {
      if (v && !(ctrl.value ?? '').trim()) ctrl.setValue(v);
    };
    fill(c.title, p.title);
    fill(c.company, p.company);
    fill(c.location, p.location);
    fill(c.description, p.description);
    if (p.country && !this.country()) this.country.set(p.country);
    if (p.contractType && !c.contractType.value) c.contractType.setValue(p.contractType);
    if (p.remoteType && !c.remoteType.value) c.remoteType.setValue(p.remoteType);
    this.readInfo.set({
      title:
        p.method === 'JOB_POSTING'
          ? 'Annonce lue : vérifiez les champs remplis avant d’importer.'
          : 'Page lue partiellement : vérifiez et complétez les champs.',
      warnings: p.warnings ?? [],
    });
  }

  /** Fermeture sans importer : le formulaire repart à vide à la prochaine ouverture. */
  protected cancel(): void {
    this.reset();
    this.closed.emit();
  }

  private reset(): void {
    this.form.reset();
    this.country.set(null);
    this.readInfo.set(null);
    this.readError.set('');
    this.lastReadUrl = '';
    this.submitted.set(false);
  }

  protected submit(): void {
    this.submitted.set(true);
    this.form.markAllAsTouched();
    if (this.form.controls.url.invalid || this.form.controls.recipientEmail.invalid) return;
    const url = (this.form.controls.url.value ?? '').trim();
    const missing = this.form.controls.title.invalid || this.form.controls.description.invalid;
    this.busy.set('import');
    // Lien seul : on lit d'abord l'annonce, puis on importe si l'intitulé et la description ont été trouvés.
    const ready$ = missing && url !== this.lastReadUrl ? this.fetchPreview() : of(true);
    ready$.pipe(map(() => this.form.valid)).subscribe((ok) => {
      if (!ok) {
        this.busy.set('');
        return;
      }
      this.send();
    });
  }

  private send(): void {
    const v = this.form.getRawValue();
    this.api
      .import({
        url: (v.url ?? '').trim(),
        title: v.title ?? '',
        company: v.company?.trim() || null,
        location: v.location?.trim() || null,
        country: this.country(),
        description: v.description ?? '',
        recipientEmail: v.recipientEmail || null,
        contractType: v.contractType,
        remoteType: v.remoteType,
      })
      .subscribe({
        next: (job) => {
          this.busy.set('');
          this.reset();
          this.imported.emit(job);
        },
        error: () => this.busy.set(''),
      });
  }
}
