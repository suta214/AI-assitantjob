import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/api/auth.service';

@Component({
  selector: 'app-forgot-password',
  imports: [ReactiveFormsModule, RouterLink],
  styleUrl: './auth.css',
  template: `
    <main>
      <p class="auth-brand" aria-hidden="true">JobAgent <span>AI</span></p>
      <div class="auth-card">
        <h1>Mot de passe oublié</h1>
        <div aria-live="polite">
          @if (done()) {
            <div class="alert alert-success" role="status">
              Si un compte existe pour cette adresse, un e-mail contenant un lien de réinitialisation vient d'être envoyé.
            </div>
          }
        </div>
        @if (!done()) {
          <p class="muted">Indiquez votre adresse e-mail : nous vous enverrons un lien pour choisir un nouveau mot de passe.</p>
          <form [formGroup]="form" (ngSubmit)="submit()" novalidate>
            <div class="field">
              <label for="email">Adresse e-mail</label>
              <input id="email" type="email" formControlName="email" autocomplete="email" required
                [attr.aria-invalid]="form.controls.email.invalid && form.controls.email.touched ? true : null"
                aria-describedby="em-err" />
              @if (form.controls.email.invalid && form.controls.email.touched) {
                <span id="em-err" class="field-error">Saisissez une adresse e-mail valide.</span>
              }
            </div>
            <button type="submit" class="btn btn-primary btn-block" [disabled]="loading()">Envoyer le lien</button>
          </form>
        }
        <div class="auth-links"><a routerLink="/login">Retour à la connexion</a></div>
      </div>
    </main>
  `,
})
export class ForgotPasswordPage {
  private readonly auth = inject(AuthService);
  protected readonly form = inject(FormBuilder).nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
  });
  protected readonly loading = signal(false);
  protected readonly done = signal(false);

  protected submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    this.loading.set(true);
    this.auth.forgotPassword(this.form.getRawValue().email).subscribe({
      next: () => {
        this.loading.set(false);
        this.done.set(true);
      },
      error: () => this.loading.set(false),
    });
  }
}
