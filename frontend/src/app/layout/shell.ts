import { Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';
import { AuthService } from '../core/api/auth.service';
import { NotificationsService } from '../core/api/notifications.service';
import { AuthStore } from '../core/auth.store';

interface NavItem {
  path: string;
  label: string;
  icon: string;
}

@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  templateUrl: './shell.html',
  styleUrl: './shell.css',
})
export class Shell implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly store = inject(AuthStore);
  protected readonly notifications = inject(NotificationsService);

  protected readonly menuOpen = signal(false);

  protected readonly nav: NavItem[] = [
    { path: '/dashboard', label: 'Tableau de bord', icon: '◧' },
    { path: '/jobs', label: 'Offres', icon: '⌕' },
    { path: '/applications', label: 'Candidatures', icon: '✉' },
    { path: '/profile', label: 'Profil et documents', icon: '☺' },
    { path: '/preferences', label: 'Préférences', icon: '⚙' },
    { path: '/settings', label: 'Agent et paramètres', icon: '⛭' },
    { path: '/notifications', label: 'Notifications', icon: '🔔' },
  ];

  ngOnInit(): void {
    this.notifications.refreshUnread();
    const timer = setInterval(() => this.notifications.refreshUnread(), 60_000);
    this.destroyRef.onDestroy(() => clearInterval(timer));
    this.router.events
      .pipe(
        filter((e) => e instanceof NavigationEnd),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe(() => this.menuOpen.set(false));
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
