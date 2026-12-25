import { effect, inject, Injectable, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { BankNotification } from '../model/credit.model';
import { environment } from '../../environments/environment';
import { AuthSession } from './auth-session';
import { NotificationsApi } from './notifications-api';

@Injectable({ providedIn: 'root' })
export class NotificationsStore {
  private readonly api = inject(NotificationsApi);
  private readonly auth = inject(AuthSession);
  readonly items = signal<BankNotification[]>([]);
  readonly state = signal<'idle' | 'loading' | 'ready' | 'auth' | 'forbidden' | 'network' | 'unavailable'>('idle');
  readonly unread = signal(0);
  readonly revision = signal(0);
  readonly toast = signal('');
  private abort: AbortController | null = null;
  private timer: ReturnType<typeof setTimeout> | null = null;
  private retryMs = 1000;
  private loaded = false;

  constructor() {
    effect(() => {
      if (this.auth.authenticated() && this.auth.isClient()) {
        if (!this.abort) { void this.load(); this.connect(); }
      } else { this.stop(); this.items.set([]); this.unread.set(0); this.loaded = false; }
    });
  }

  async load(): Promise<void> {
    if (!this.loaded) this.state.set('loading');
    try {
      const [items, count] = await Promise.all([
        firstValueFrom(this.api.mine()), firstValueFrom(this.api.unreadCount()),
      ]);
      const previous = new Set(this.items().map(item => item.id));
      const newItem = this.loaded && items.find(item => !previous.has(item.id));
      this.items.set(items);
      this.unread.set(count.unread);
      this.loaded = true;
      this.state.set('ready');
      this.revision.update(value => value + 1);
      if (newItem) {
        this.toast.set(newItem.message);
        setTimeout(() => this.toast.set(''), 5000);
      }
    } catch (error: unknown) {
      const status = typeof error === 'object' && error !== null && 'status' in error ? Number(error.status) : 0;
      this.state.set(status === 401 ? 'auth' : status === 403 ? 'forbidden' : status === 0 ? 'network' : 'unavailable');
    }
  }

  async markRead(id: string): Promise<void> {
    try {
      await firstValueFrom(this.api.markRead(id));
      await this.load();
    } catch { this.state.set('unavailable'); }
  }

  async markAllRead(): Promise<void> {
    try {
      await firstValueFrom(this.api.markAllRead());
      await this.load();
    } catch { this.state.set('unavailable'); }
  }

  private connect(): void {
    if (this.abort) return;
    const abort = new AbortController();
    this.abort = abort;
    void this.listen(abort).finally(() => {
      if (this.abort !== abort) return;
      this.abort = null;
      if (this.auth.authenticated() && this.auth.isClient()) {
        this.timer = setTimeout(() => { void this.load(); this.connect(); }, this.retryMs);
        this.retryMs = Math.min(this.retryMs * 2, 30000);
      }
    });
  }

  private async listen(abort: AbortController): Promise<void> {
    try {
      const token = await this.auth.token();
      if (!token || abort.signal.aborted) return;
      const response = await fetch(environment.apiBaseUrl + '/EBANK-BOOT/api/notifications/events', {
        headers: { Authorization: 'Bearer ' + token, Accept: 'text/event-stream' }, signal: abort.signal,
      });
      if (!response.ok || !response.body) return;
      this.retryMs = 1000;
      const reader = response.body.getReader();
      const decoder = new TextDecoder();
      let buffer = '';
      while (!abort.signal.aborted) {
        const { done, value } = await reader.read();
        if (done) break;
        buffer += decoder.decode(value, { stream: true }).replace(/\r/g, '');
        let end = buffer.indexOf('\n\n');
        while (end >= 0) {
          if (buffer.slice(0, end).includes('event:refresh')) void this.load();
          buffer = buffer.slice(end + 2);
          end = buffer.indexOf('\n\n');
        }
      }
    } catch { /* Reconnection is scheduled after stream termination. */ }
  }

  private stop(): void {
    this.abort?.abort();
    this.abort = null;
    if (this.timer) clearTimeout(this.timer);
    this.timer = null;
  }
}
