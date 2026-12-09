import { Component, inject, signal } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/api/auth.service';

export function passwordsMatch(group: AbstractControl): ValidationErrors | null {
  const pwd = group.get('password')?.value as string | undefined;
  const confirm = group.get('confirm')?.value as string | undefined;
  return pwd && confirm && pwd !== confirm ? { mismatch: true } : null;
}

@Component({
  selector: 'app-register',
  imports: [ReactiveFormsModule, RouterLink],
  styleUrl: './auth.css',
  template: `
    <main>
      <p class="auth-brand" aria-hidden="true">JobAgent <span>AI</span></p>
      <div class="auth-card">
        <h1>Créer un compte</h1>
        <form [formGroup]="form" (ngSubmit)="submit()" novalidate>
          <div class="field">
            <label for="fullName">Nom complet</label>
            <input id="fullName" type="text" formControlName="fullName" autocomplete="name" required
              [attr.aria-invalid]="show('fullName')" aria-describedby="fn-err" />
            @if (show('fullName')) {
              <span id="fn-err" class="field-error">Le nom est requis.</span>
            }
          </div>
          <div class="field">
            <label for="email">Adresse e-mail</label>
            <input id="email" type="email" formControlName="email" autocomplete="email" required
              [attr.aria-invalid]="show('email')" aria-describedby="em-err" />
            @if (show('email')) {
              <span id="em-err" class="field-error">Saisissez une adresse e-mail valide.</span>
            }
          </div>
          <div class="field">
            <label for="password">Mot de passe</label>
            <span class="hint" id="pwd-hint">10 caractères minimum.</span>
            <input id="password" type="password" formControlName="password" autocomplete="new-password" required
              [attr.aria-invalid]="show('password')" aria-describedby="pwd-hint pwd-err" />
            @if (show('password')) {
              <span id="pwd-err" class="field-error">Le mot de passe doit contenir au moins 10 caractères.</span>
            }
          </div>
          <div class="field">
            <label for="confirm">Confirmer le mot de passe</label>
            <input id="confirm" type="password" formControlName="confirm" autocomplete="new-password" required
              [attr.aria-invalid]="mismatch()" aria-describedby="cf-err" />
            @if (mismatch()) {
              <span id="cf-err" class="field-error">Les mots de passe ne correspondent pas.</span>
            }
          </div>
          <button type="submit" class="btn btn-primary btn-block" [disabled]="loading()">
            @if (loading()) {
              <span class="spinner" aria-hidden="true"></span>
            }
            Créer mon compte
          </button>
        </form>
        <div class="auth-links">
          <span>Déjà inscrite ou inscrit ? <a routerLink="/login">Se connecter</a></span>
        </div>
      </div>
    </main>
  `,
})
export class RegisterPage {
  private readonly fb = inject(FormBuilder);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly loading = signal(false);
  protected readonly submitted = signal(false);

  protected readonly form = this.fb.nonNullable.group(
    {
      fullName: ['', [Validators.required, Validators.maxLength(200)]],
      email: ['', [Validators.required, Validators.email]],
      password: ['', [Validators.required, Validators.minLength(10)]],
      confirm: ['', Validators.required],
    },
    { validators: passwordsMatch },
  );

  protected show(name: 'fullName' | 'email' | 'password'): true | null {
    const c = this.form.controls[name];
    return c.invalid && (c.touched || this.submitted()) ? true : null;
  }

  protected mismatch(): true | null {
    const c = this.form.controls.confirm;
    return (this.form.hasError('mismatch') || c.invalid) && (c.touched || this.submitted()) ? true : null;
  }

  protected submit(): void {
    this.submitted.set(true);
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    const { fullName, email, password } = this.form.getRawValue();
    this.loading.set(true);
    this.auth.register({ fullName, email, password }).subscribe({
      next: () => {
        this.loading.set(false);
        void this.router.navigateByUrl('/onboarding');
      },
      error: () => this.loading.set(false),
    });
  }
}
