import { Component, inject, input, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { JobsService } from '../../core/api/jobs.service';
import { COMMON_COUNTRIES, CONTRACT_TYPE_LABELS, REMOTE_TYPE_LABELS } from '../../core/labels';
import { ContractType, JobDetail, RemoteType } from '../../core/models';
import { Dialog } from '../../shared/dialog';

@Component({
  selector: 'app-import-job-dialog',
  imports: [ReactiveFormsModule, Dialog],
  template: `
    <app-dialog heading="Importer une offre" [open]="open()" (closed)="closed.emit()">
      <p class="muted small">Collez les informations d'une offre trouvée ailleurs ; elle sera notée comme les autres.</p>
      <form [formGroup]="form" (ngSubmit)="submit()" novalidate>
        <div class="form-grid">
          <div class="field full">
            <label for="imp-url">Lien de l'offre (URL)</label>
            <input id="imp-url" type="url" formControlName="url" required [attr.aria-invalid]="bad('url')" aria-describedby="imp-url-err" />
            @if (bad('url')) {
              <span id="imp-url-err" class="field-error">Une URL valide commençant par http(s):// est requise.</span>
            }
          </div>
          <div class="field">
            <label for="imp-title">Intitulé du poste</label>
            <input id="imp-title" type="text" formControlName="title" required [attr.aria-invalid]="bad('title')" />
            @if (bad('title')) {
              <span class="field-error">L'intitulé est requis.</span>
            }
          </div>
          <div class="field">
            <label for="imp-company">Entreprise</label>
            <input id="imp-company" type="text" formControlName="company" required [attr.aria-invalid]="bad('company')" />
            @if (bad('company')) {
              <span class="field-error">L'entreprise est requise.</span>
            }
          </div>
          <div class="field">
            <label for="imp-location">Lieu</label>
            <input id="imp-location" type="text" formControlName="location" required [attr.aria-invalid]="bad('location')" />
            @if (bad('location')) {
              <span class="field-error">Le lieu est requis.</span>
            }
          </div>
          <div class="field">
            <label for="imp-country">Pays (code ISO)</label>
            <input id="imp-country" type="text" formControlName="country" list="imp-countries" maxlength="2" required
              [attr.aria-invalid]="bad('country')" />
            <datalist id="imp-countries">
              @for (c of countries; track c.code) {
                <option [value]="c.code">{{ c.name }}</option>
              }
            </datalist>
            @if (bad('country')) {
              <span class="field-error">Code pays à deux lettres requis.</span>
            }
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
            <textarea id="imp-desc" rows="8" formControlName="description" required [attr.aria-invalid]="bad('description')"></textarea>
            @if (bad('description')) {
              <span class="field-error">La description est requise.</span>
            }
          </div>
        </div>
        <div class="row end">
          <button type="button" class="btn" (click)="closed.emit()">Annuler</button>
          <button type="submit" class="btn btn-primary" [disabled]="busy()">
            @if (busy()) {
              <span class="spinner" aria-hidden="true"></span>
            }
            Importer
          </button>
        </div>
      </form>
    </app-dialog>
  `,
})
export class ImportJobDialog {
  private readonly api = inject(JobsService);
  readonly open = input(false);
  readonly closed = output<void>();
  readonly imported = output<JobDetail>();

  protected readonly countries = COMMON_COUNTRIES;
  protected readonly contracts = Object.entries(CONTRACT_TYPE_LABELS) as [ContractType, string][];
  protected readonly remotes = Object.entries(REMOTE_TYPE_LABELS) as [RemoteType, string][];
  protected readonly busy = signal(false);
  protected readonly submitted = signal(false);

  protected readonly form = inject(FormBuilder).group({
    url: ['', [Validators.required, Validators.pattern(/^https?:\/\/.+/i)]],
    title: ['', Validators.required],
    company: ['', Validators.required],
    location: ['', Validators.required],
    country: ['', [Validators.required, Validators.pattern(/^[A-Za-z]{2}$/)]],
    description: ['', Validators.required],
    recipientEmail: ['', Validators.email],
    contractType: [null as ContractType | null],
    remoteType: [null as RemoteType | null],
  });

  protected bad(name: keyof typeof this.form.controls): true | null {
    const c = this.form.controls[name];
    return c.invalid && (c.touched || this.submitted()) ? true : null;
  }

  protected submit(): void {
    this.submitted.set(true);
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    const v = this.form.getRawValue();
    this.busy.set(true);
    this.api
      .import({
        url: v.url ?? '',
        title: v.title ?? '',
        company: v.company ?? '',
        location: v.location ?? '',
        country: (v.country ?? '').toUpperCase(),
        description: v.description ?? '',
        recipientEmail: v.recipientEmail || null,
        contractType: v.contractType,
        remoteType: v.remoteType,
      })
      .subscribe({
        next: (job) => {
          this.busy.set(false);
          this.form.reset();
          this.submitted.set(false);
          this.imported.emit(job);
        },
        error: () => this.busy.set(false),
      });
  }
}
