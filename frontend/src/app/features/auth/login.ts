import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/api/auth.service';
import { errorMessage } from '../../core/http/error.interceptor';

@Component({
  selector: 'app-login',
  imports: [ReactiveFormsModule, RouterLink],
  styleUrl: './auth.css',
  template: `
    <main>
      <p class="auth-brand" aria-hidden="true">JobAgent <span>AI</span></p>
      <div class="auth-card">
        <h1>Connexion</h1>
        @if (error()) {
          <div class="alert alert-danger" role="alert">{{ error() }}</div>
        }
        <form [formGroup]="form" (ngSubmit)="submit()" novalidate>
          <div class="field">
            <label for="email">Adresse e-mail</label>
            <input id="email" type="email" formControlName="email" autocomplete="email" required
              [attr.aria-invalid]="invalid('email')" aria-describedby="email-err" />
            @if (invalid('email')) {
              <span id="email-err" class="field-error">Saisissez une adresse e-mail valide.</span>
            }
          </div>
          <div class="field">
            <label for="password">Mot de passe</label>
            <input id="password" type="password" formControlName="password" autocomplete="current-password" required
              [attr.aria-invalid]="invalid('password')" aria-describedby="pwd-err" />
            @if (invalid('password')) {
              <span id="pwd-err" class="field-error">Le mot de passe est requis.</span>
            }
          </div>
          <button type="submit" class="btn btn-primary btn-block" [disabled]="loading()">
            @if (loading()) {
              <span class="spinner" aria-hidden="true"></span>
            }
            Se connecter
          </button>
        </form>
        <div class="auth-links">
          <a routerLink="/forgot-password">Mot de passe oublié ?</a>
          <span>Pas encore de compte ? <a routerLink="/register">Créer un compte</a></span>
        </div>
      </div>
    </main>
  `,
})
export class LoginPage {
  private readonly fb = inject(FormBuilder);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  /** Lié au paramètre de requête `returnUrl`. */
  readonly returnUrl = input<string>();

  protected readonly loading = signal(false);
  protected readonly error = signal('');
  protected readonly submitted = signal(false);

  protected readonly form = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required],
  });

  protected invalid(name: 'email' | 'password'): true | null {
    const c = this.form.controls[name];
    return c.invalid && (c.touched || this.submitted()) ? true : null;
  }

  protected submit(): void {
    this.submitted.set(true);
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    this.loading.set(true);
    this.error.set('');
    this.auth.login(this.form.getRawValue()).subscribe({
      next: (user) => {
        this.loading.set(false);
        const target = !user.onboardingCompleted ? '/onboarding' : safeReturnUrl(this.returnUrl()) ?? '/dashboard';
        void this.router.navigateByUrl(target);
      },
      error: (err: unknown) => {
        this.loading.set(false);
        this.error.set(
          err instanceof HttpErrorResponse && err.status === 401
            ? 'Adresse e-mail ou mot de passe incorrect.'
            : errorMessage(err),
        );
      },
    });
  }
}

/** N'accepte que des chemins internes (évite les redirections ouvertes). */
export function safeReturnUrl(url: string | undefined | null): string | null {
  if (!url || !url.startsWith('/') || url.startsWith('//') || url.startsWith('/login')) return null;
  return url;
}
