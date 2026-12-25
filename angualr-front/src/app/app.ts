import { toSignal } from '@angular/core/rxjs-interop';
import { DatePipe } from '@angular/common';
import { filter, map } from 'rxjs';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterOutlet } from '@angular/router';
import { Navbar } from './components/navbar/navbar';
import { Theme } from './services/theme';
import { AuthSession } from './services/auth-session';
import { NotificationsStore } from './services/notifications-store';
import { BankNotification } from './model/credit.model';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, Navbar, DatePipe],
  templateUrl: './app.html',
  styleUrl: './app.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class App {
  private readonly router = inject(Router);
  readonly theme = inject(Theme);
  readonly auth = inject(AuthSession);
  readonly notifications = inject(NotificationsStore);
  readonly notificationMenuOpen = signal(false);
  readonly today = new Intl.DateTimeFormat('fr-FR', {
    day: 'numeric',
    month: 'long',
    year: 'numeric',
  }).format(new Date());
  readonly sectionTitle = toSignal(
    this.router.events.pipe(
      filter((event) => event instanceof NavigationEnd),
      map((event) => this.titleFor(event.urlAfterRedirects)),
    ),
    { initialValue: this.titleFor(this.router.url) },
  );

  async openNotification(item: BankNotification): Promise<void> {
    if (!item.readAt) await this.notifications.markRead(item.id);
    this.notificationMenuOpen.set(false);
    await this.router.navigate(['/credit'], { queryParams: { reference: item.reference } });
  }

  private titleFor(path: string): string {
    if (path.startsWith('/bot')) return 'Assistant bancaire';
    if (path.startsWith('/credit')) return 'Mes demandes';
    if (path.startsWith('/advisor')) return 'Conseiller';
    if (path.startsWith('/notifications')) return 'Notifications';
    if (path.startsWith('/telegram')) return 'Telegram';
    return 'Vue d’ensemble';
  }
}
