import { AssistantChat } from '../features/assistant/assistant-chat';
import { Location } from '@angular/common';
import { Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';
import { AuthService } from '../core/api/auth.service';
import { NotificationsService } from '../core/api/notifications.service';
import { AuthStore } from '../core/auth.store';
import { BrandMark } from '../shared/brand-mark';

/** Icônes au trait (24 × 24), dessinées pour l'application. */
export const ICONS: Record<string, string> = {
  dashboard: 'M4 4h7v7H4z M13 4h7v4h-7z M13 10h7v10h-7z M4 13h7v7H4z',
  campaigns: 'M12 3a9 9 0 1 0 0 18a9 9 0 0 0 0-18z M15.5 8.5l-2 5-5 2 2-5z',
  jobs: 'M4 8h16v11H4z M9 8V5h6v3 M4 13h16',
  applications: 'M21 3L10 14 M21 3l-7 18-4-7-7-4z',
  profile: 'M12 12a4 4 0 1 0 0-8a4 4 0 0 0 0 8z M4.5 20.5c1.4-3.6 4.2-5.5 7.5-5.5s6.1 1.9 7.5 5.5',
  preferences: 'M4 7h9 M17 7h3 M15 5v4 M4 17h3 M11 17h9 M9 15v4',
  settings: 'M12 9a3 3 0 1 0 0 6a3 3 0 0 0 0-6z M12 2.5v3 M12 18.5v3 M2.5 12h3 M18.5 12h3 M5.3 5.3l2.1 2.1 M16.6 16.6l2.1 2.1 M5.3 18.7l2.1-2.1 M16.6 7.4l2.1-2.1',
  agenda: 'M4 6h16v14H4z M4 10h16 M8 3v5 M16 3v5 M8 14h3',
  bell: 'M6 16v-5a6 6 0 0 1 12 0v5l1.5 2h-15z M10 20.5a2 2 0 0 0 4 0',
  admin: 'M12 3l8 3v6c0 4.8-3.4 7.9-8 9c-4.6-1.1-8-4.2-8-9V6z',
  logout: 'M14 4h5v16h-5 M9.5 8l-4 4 4 4 M5.5 12H15',
  menu: 'M4 7h16 M4 12h16 M4 17h16',
  back: 'M19 12H5 M11 6l-6 6 6 6',
};

interface NavItem {
  path: string;
  label: string;
  icon: string;
}

@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, BrandMark, AssistantChat],
  templateUrl: './shell.html',
  styleUrl: './shell.css',
})
export class Shell implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly store = inject(AuthStore);
  protected readonly notifications = inject(NotificationsService);

  private readonly location = inject(Location);

  protected readonly menuOpen = signal(false);
  /** Bouton Retour : masqué sur le tableau de bord (page d'accueil). */
  protected readonly showBack = signal(false);
  /** Pages visitées dans l'application, pour savoir si un retour est possible. */
  private visited = 0;

  protected readonly icons = ICONS;
  protected readonly nav: NavItem[] = [
    { path: '/dashboard', label: 'Tableau de bord', icon: 'dashboard' },
    { path: '/campaigns', label: 'Campagnes', icon: 'campaigns' },
    { path: '/jobs', label: 'Opportunités', icon: 'jobs' },
    { path: '/applications', label: 'Candidatures', icon: 'applications' },
    { path: '/agenda', label: 'Échéances', icon: 'agenda' },
    { path: '/profile', label: 'Profil et documents', icon: 'profile' },
    { path: '/preferences', label: 'Préférences', icon: 'preferences' },
    { path: '/settings', label: 'Agent et paramètres', icon: 'settings' },
    { path: '/notifications', label: 'Notifications', icon: 'bell' },
  ];

  /** Initiales affichées dans la pastille du compte. */
  protected initials(): string {
    const name = this.store.user()?.fullName?.trim() ?? '';
    const parts = name.split(/\s+/).filter(Boolean);
    return ((parts[0]?.[0] ?? '') + (parts.length > 1 ? parts[parts.length - 1][0] : '')).toUpperCase() || '?';
  }

  ngOnInit(): void {
    this.notifications.refreshUnread();
    const timer = setInterval(() => this.notifications.refreshUnread(), 60_000);
    this.destroyRef.onDestroy(() => clearInterval(timer));
    this.router.events
      .pipe(
        filter((e) => e instanceof NavigationEnd),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe(() => {
        this.menuOpen.set(false);
        this.visited++;
        this.updateBack();
      });
    this.updateBack();
  }

  private updateBack(): void {
    this.showBack.set(!this.router.url.startsWith('/dashboard'));
  }

  /** Revient à la page précédente de l'application, sinon au tableau de bord. */
  protected goBack(): void {
    if (this.visited > 1) {
      this.visited -= 2;
      this.location.back();
    } else {
      void this.router.navigate(['/dashboard']);
    }
  }

  protected toggleMenu(): void {
    this.menuOpen.update((v) => !v);
  }

  protected logout(): void {
    this.auth.logout().subscribe(() => {
      this.auth.csrf().subscribe({ error: () => undefined });
      void this.router.navigate(['/login']);
    });
  }
}
