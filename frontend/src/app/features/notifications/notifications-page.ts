import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { NotificationsService } from '../../core/api/notifications.service';
import { AppNotification } from '../../core/models';

@Component({
  selector: 'app-notifications-page',
  imports: [DatePipe, RouterLink],
  template: `
    <div class="page">
      <div class="page-header">
        <h1>Notifications</h1>
        <span class="spacer"></span>
        <label class="check"><input type="checkbox" [checked]="unreadOnly()" (change)="toggleUnread()" /> Non lues uniquement</label>
        <button type="button" class="btn btn-sm" (click)="markAll()" [disabled]="!items().length">Tout marquer comme lu</button>
      </div>
      @if (loading()) {
        <p class="card empty">Chargement…</p>
      } @else if (!items().length) {
        <p class="card empty">Aucune notification.</p>
      } @else {
        <ul class="list-plain">
          @for (n of items(); track n.id) {
            <li class="item-card" [class.muted]="n.read">
              <div class="row">
                <strong>{{ n.title }}</strong>
                <span class="spacer"></span>
                <span class="small muted">{{ n.createdAt | date: 'dd/MM/yyyy HH:mm' }}</span>
              </div>
              <p class="plain-text">{{ n.body }}</p>
              <div class="row">
                @if (n.link && n.link.startsWith('/')) {
                  <a class="btn-link" [routerLink]="n.link">Ouvrir</a>
                }
                @if (!n.read) {
                  <button type="button" class="btn btn-sm" (click)="markRead(n)">Marquer comme lue</button>
                }
              </div>
            </li>
          }
        </ul>
      }
    </div>
  `,
})
export class NotificationsPage implements OnInit {
  private readonly api = inject(NotificationsService);
  protected readonly items = signal<AppNotification[]>([]);
  protected readonly loading = signal(true);
  protected readonly unreadOnly = signal(false);

  ngOnInit(): void {
    this.load();
  }

  protected toggleUnread(): void {
    this.unreadOnly.update((v) => !v);
    this.load();
  }

  protected markRead(n: AppNotification): void {
    this.api.markRead(n.id).subscribe(() => this.items.update((l) => l.map((x) => (x.id === n.id ? { ...x, read: true } : x))));
  }

  protected markAll(): void {
    this.api.markAllRead().subscribe(() => this.load());
  }

  private load(): void {
    this.loading.set(true);
    this.api.list(this.unreadOnly()).subscribe({
      next: (l) => {
        this.items.set(l);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }
}
