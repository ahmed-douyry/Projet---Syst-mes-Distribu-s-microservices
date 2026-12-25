import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { Theme } from '../../services/theme';
import { AuthSession } from '../../services/auth-session';
import { NotificationsStore } from '../../services/notifications-store';

@Component({
  selector: 'app-navbar',
  imports: [RouterLink, RouterLinkActive],
  templateUrl: './navbar.html',
  styleUrl: './navbar.css',
  host: { '[class.nav-collapsed]': 'collapsed()' },
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Navbar {
  readonly theme = inject(Theme);
  readonly auth = inject(AuthSession);
  readonly notifications = inject(NotificationsStore);
  readonly menuOpen = signal(false);
  readonly collapsed = signal(this.initialCollapsed());
  readonly menuButton = viewChild<ElementRef<HTMLButtonElement>>('menuButton');

  toggleMenu(): void {
    this.menuOpen.update((value) => !value);
  }

  closeMenu(): void {
    this.menuOpen.set(false);
    this.menuButton()?.nativeElement.focus();
  }

  toggleCollapsed(): void {
    this.collapsed.update((value) => !value);
    try {
      localStorage.setItem('ebank-sidebar', this.collapsed() ? 'collapsed' : 'expanded');
    } catch {
      /* The sidebar remains usable without local storage. */
    }
  }

  private initialCollapsed(): boolean {
    try {
      return localStorage.getItem('ebank-sidebar') === 'collapsed';
    } catch {
      return false;
    }
  }
}
