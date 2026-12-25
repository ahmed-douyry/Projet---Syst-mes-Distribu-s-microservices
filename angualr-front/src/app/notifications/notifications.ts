import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { BankNotification } from '../model/credit.model';
import { NotificationsStore } from '../services/notifications-store';

@Component({
  selector: 'app-notifications',
  imports: [DatePipe],
  templateUrl: './notifications.html',
  styleUrl: './notifications.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Notifications {
  readonly store = inject(NotificationsStore);
  private readonly router = inject(Router);
  readonly tab = signal<'all' | 'unread' | 'read'>('all');
  readonly visible = computed(() => this.store.items().filter(item =>
    this.tab() === 'all' || (this.tab() === 'unread' ? !item.readAt : !!item.readAt)));
  readonly groups = computed(() => {
    const items = this.visible();
    return ['Aujourd’hui', 'Hier', 'Cette semaine', 'Plus anciennes'].map(label => ({
      label, items: items.filter(item => this.groupFor(item.createdAt) === label),
    })).filter(group => group.items.length);
  });

  async open(item: BankNotification): Promise<void> {
    if (!item.readAt) await this.store.markRead(item.id);
    await this.router.navigate(['/credit'], { queryParams: { reference: item.reference } });
  }

  groupFor(date: string): string {
    const today = new Date();
    const event = new Date(date);
    const todayStart = new Date(today.getFullYear(), today.getMonth(), today.getDate()).getTime();
    const eventStart = new Date(event.getFullYear(), event.getMonth(), event.getDate()).getTime();
    const days = Math.round((todayStart - eventStart) / 86400000);
    return days <= 0 ? 'Aujourd’hui' : days === 1 ? 'Hier' : days < 7 ? 'Cette semaine' : 'Plus anciennes';
  }

  elapsed(date: string): string {
    const minutes = Math.max(0, Math.floor((Date.now() - new Date(date).getTime()) / 60000));
    return minutes < 60 ? `il y a ${minutes} min` : minutes < 1440 ? `il y a ${Math.floor(minutes / 60)} h` : `il y a ${Math.floor(minutes / 1440)} j`;
  }
}
