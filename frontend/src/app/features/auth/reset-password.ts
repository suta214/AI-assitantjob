import { Component, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/api/auth.service';
import { AuthAside } from './auth-aside';
import { passwordsMatch } from './register';

@Component({
  selector: 'app-reset-password',
  imports: [ReactiveFormsModule, RouterLink, AuthAside],
  styleUrl: './auth.css',
  template: `
    <app-auth-aside />
    <main>
      <div class="auth-card">
        <h1>Nouveau mot de passe</h1>
        <div aria-live="polite">
          @if (done()) {
            <div class="alert alert-success" role="status">
              Votre mot de passe a été modifié. Vous pouvez maintenant vous connecter.
            </div>
          }
        </div>
        @if (!token()) {
          <div class="alert alert-danger" role="alert">
            Lien invalide : le jeton de réinitialisation est absent. Refaites une demande depuis « Mot de passe oublié ».
          </div>
        } @else if (!done()) {
          <form [formGroup]="form" (ngSubmit)="submit()" novalidate>
            <div class="field">
              <label for="password">Nouveau mot de passe</label>
              <span class="hint" id="pwd-hint">10 caractères minimum.</span>
              <input id="password" type="password" formControlName="password" autocomplete="new-password" required
                [attr.aria-invalid]="form.controls.password.invalid && form.controls.password.touched ? true : null"
                aria-describedby="pwd-hint pwd-err" />
              @if (form.controls.password.invalid && form.controls.password.touched) {
                <span id="pwd-err" class="field-error">Le mot de passe doit contenir au moins 10 caractères.</span>
              }
            </div>
            <div class="field">
              <label for="confirm">Confirmer le mot de passe</label>
              <input id="confirm" type="password" formControlName="confirm" autocomplete="new-password" required
                [attr.aria-invalid]="form.hasError('mismatch') && form.controls.confirm.touched ? true : null"
                aria-describedby="cf-err" />
              @if (form.hasError('mismatch') && form.controls.confirm.touched) {
                <span id="cf-err" class="field-error">Les mots de passe ne correspondent pas.</span>
              }
            </div>
            <button type="submit" class="btn btn-primary btn-block" [disabled]="loading()">Enregistrer</button>
          </form>
        }
        <div class="auth-links"><a routerLink="/login">Aller à la connexion</a></div>
      </div>
    </main>
  `,
})
export class ResetPasswordPage {
  private readonly auth = inject(AuthService);
  /** Paramètre de requête `token`. */
  readonly token = input<string>();

  protected readonly form = inject(FormBuilder).nonNullable.group(
    {
      password: ['', [Validators.required, Validators.minLength(10)]],
      confirm: ['', Validators.required],
    },
    { validators: passwordsMatch },
  );
  protected readonly loading = signal(false);
  protected readonly done = signal(false);

  protected submit(): void {
    this.form.markAllAsTouched();
    const token = this.token();
    if (this.form.invalid || !token) return;
    this.loading.set(true);
    this.auth.resetPassword(token, this.form.getRawValue().password).subscribe({
      next: () => {
        this.loading.set(false);
        this.done.set(true);
      },
      error: () => this.loading.set(false),
    });
  }
}
