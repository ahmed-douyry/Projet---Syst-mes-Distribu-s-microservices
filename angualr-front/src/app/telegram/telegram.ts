import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MarkdownComponent } from 'ngx-markdown';
import { TelegramConversationApi, TelegramMessage } from '../services/telegram-conversation-api';
import { ChangeDetectionStrategy, Component, ElementRef, OnDestroy, OnInit, ViewChild, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import QRCode from 'qrcode';
import { TelegramLinkStatus, TelegramPairingCode } from '../model/credit.model';
import { CreditApi } from '../services/credit-api';

@Component({
  selector: 'app-telegram',
  imports: [DatePipe, FormsModule, MarkdownComponent],
  templateUrl: './telegram.html',
  styleUrl: './telegram.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Telegram implements OnInit, OnDestroy {
  @ViewChild('messageList') messageList?: ElementRef<HTMLElement>;
  private readonly api = inject(CreditApi);
  private readonly chat = inject(TelegramConversationApi);
  readonly status = signal<TelegramLinkStatus | null>(null);
  readonly botAvailable = signal(false);
  readonly code = signal<TelegramPairingCode | null>(null);
  readonly loading = signal(true);
  readonly issuing = signal(false);
  readonly error = signal('');
  readonly copied = signal(false);
  readonly qrCode = signal('');
  readonly botLink = signal('');
  readonly verificationMessage = signal('');
  readonly alertEnabled = signal(false);
  readonly messages = signal<TelegramMessage[]>([]);
  readonly chatLoading = signal(false);
  readonly sending = signal(false);
  readonly typing = signal(false);
  readonly connected = signal(false);
  readonly expanded = signal(false);
  readonly searchOpen = signal(false);
  readonly search = signal('');
  readonly draft = signal('');
  readonly confirmUnlink = signal(false);
  readonly hasOlder = signal(true);
  readonly suggestions = ['Consulter mon solde', 'Mes comptes bancaires'];
  private streamAbort: AbortController | null = null;
  private reconnectTimer: ReturnType<typeof setTimeout> | null = null;
  private retryDelay = 1000;
  private started = false;
  private destroyed = false;
  lastAttempt: { content: string; correlationId: string } | null = null;
  private pollTimer: ReturnType<typeof setInterval> | null = null;
  private pollTimeout: ReturnType<typeof setTimeout> | null = null;

  ngOnInit(): void {
    void this.load();
    void firstValueFrom(this.api.telegramAvailability())
      .then(status => {
        this.botAvailable.set(status.enabled && !!status.username);
        this.botLink.set(status.enabled && status.username ? `https://t.me/${status.username}` : '');
      })
      .catch(() => this.botAvailable.set(false));
  }
  ngOnDestroy(): void {
    this.destroyed = true;
    this.stopStatusPolling();
    this.stopStream();
  }

  async load(silent = false): Promise<void> {
    if (!silent) {
      this.loading.set(true);
      this.error.set('');
      this.verificationMessage.set('');
    }
    try {
      const status = await firstValueFrom(this.api.telegramStatus());
      this.status.set(status);
      this.verificationMessage.set(status.linked
        ? 'Liaison confirmée avec Telegram.'
        : 'Pas encore de liaison enregistrée. Ouvrez le bot et appuyez sur Démarrer, ou envoyez /link suivi du code.');
      if (status.linked) {
        this.stopStatusPolling();
        try { await firstValueFrom(this.api.refreshTelegramIdentity()); }
        catch { if (!silent) this.error.set('Impossible de vérifier votre identité bancaire pour Telegram. Réessayez.'); }
        try { this.alertEnabled.set((await firstValueFrom(this.api.telegramAlerts())).enabled); } catch { this.alertEnabled.set(false); }
        if (!this.started) { this.started = true; void this.loadMessages(); this.startStream(); }
      } else if (this.started) {
        this.started = false;
        this.stopStream();
        this.messages.set([]);
      }
    } catch {
      if (!silent) this.error.set('Le statut de liaison est indisponible. Réessayez plus tard.');
    } finally {
      if (!silent) this.loading.set(false);
    }
  }

  async issueCode(): Promise<void> {
    if (this.issuing()) return;
    if (!this.botAvailable()) {
      this.error.set('La liaison Telegram est indisponible dans cet environnement. Le bot doit être activé avec un token valide.');
      return;
    }
    this.issuing.set(true);
    this.error.set('');
    try {
      const pairing = await firstValueFrom(this.api.createPairingCode());
      this.code.set(pairing);
      this.qrCode.set(await QRCode.toDataURL(`${this.botLink()}?start=${pairing.code}`, {
        errorCorrectionLevel: 'M', margin: 2, width: 220,
        color: { dark: '#172033', light: '#ffffff' },
      }));
      this.copied.set(false);
      this.verificationMessage.set('En attente de la confirmation dans Telegram…');
      this.startStatusPolling(pairing.expiresAt);
    } catch {
      this.code.set(null);
      this.qrCode.set('');
      this.error.set('Impossible de générer un code de liaison. Réessayez.');
    } finally {
      this.issuing.set(false);
    }
  }

  private startStatusPolling(expiresAt: string): void {
    this.stopStatusPolling();
    this.pollTimer = setInterval(() => { void this.load(true); }, 2500);
    const remainingMs = Math.max(0, new Date(expiresAt).getTime() - Date.now());
    this.pollTimeout = setTimeout(() => {
      this.stopStatusPolling();
      if (!this.status()?.linked) {
        this.verificationMessage.set('Ce code a expiré. Générez-en un nouveau pour réessayer.');
      }
    }, remainingMs);
  }

  private stopStatusPolling(): void {
    if (this.pollTimer) clearInterval(this.pollTimer);
    if (this.pollTimeout) clearTimeout(this.pollTimeout);
    this.pollTimer = null;
    this.pollTimeout = null;
  }

  async copyCode(): Promise<void> {
    const code = this.code()?.code;
    if (!code) return;
    try {
      await navigator.clipboard.writeText(code);
      this.copied.set(true);
    } catch {
      this.copied.set(false);
    }
  }
  async loadMessages(before?: string): Promise<void> {
    if (!before) this.chatLoading.set(true);
    const area = this.messageList?.nativeElement;
    const previousHeight = area?.scrollHeight ?? 0;
    const previousTop = area?.scrollTop ?? 0;
    try {
      const page = await firstValueFrom(this.chat.messages(before));
      this.hasOlder.set(page.length === 30);
      this.messages.update(existing => {
        const all = before ? [...page, ...existing] : [...existing, ...page];
        return [...new Map(all.map(message => [message.id, message])).values()]
          .sort((a, b) => a.createdAt.localeCompare(b.createdAt));
      });
      setTimeout(() => {
        if (area && before) area.scrollTop = previousTop + area.scrollHeight - previousHeight;
        else this.scrollToBottom();
      });
    } catch { this.error.set('Impossible de charger la conversation.'); }
    finally { this.chatLoading.set(false); }
  }

  loadOlder(): void {
    const oldest = this.messages()[0];
    if (oldest && this.hasOlder()) void this.loadMessages(oldest.createdAt);
  }

  send(): void {
    const content = this.draft().trim();
    if (!content || this.sending()) return;
    this.draft.set('');
    const correlationId = crypto.randomUUID();
    this.upsert({ id: correlationId, source: 'WEB', sender: 'USER', content, status: 'PROCESSING', createdAt: new Date().toISOString() });
    this.submit(content, correlationId);
  }

  retry(): void {
    if (this.lastAttempt && !this.sending()) this.submit(this.lastAttempt.content, this.lastAttempt.correlationId);
  }

  private submit(content: string, correlationId: string): void {
    this.sending.set(true);
    this.error.set('');
    this.lastAttempt = { content, correlationId };
    firstValueFrom(this.chat.send(content, correlationId)).then(message => {
      this.upsert(message);
      this.messages.update(items => items.filter(item => item.id !== correlationId));
      this.lastAttempt = null;
      void this.loadMessages();
    }).catch(() => { this.messages.update(items => items.map(item => item.id === correlationId ? { ...item, status: 'FAILED' as const } : item)); this.error.set('Envoi impossible. Réessayez.'); })
      .finally(() => this.sending.set(false));
  }

  onKeydown(event: KeyboardEvent): void {
    if (event.key === 'Enter' && !event.shiftKey) { event.preventDefault(); this.send(); }
  }

  async unlink(): Promise<void> {
    try {
      await firstValueFrom(this.chat.unlink());
      this.confirmUnlink.set(false);
      this.started = false;
      this.stopStream();
      this.messages.set([]);
      this.code.set(null);
      await this.load();
    } catch { this.error.set('Dissociation impossible. Réessayez.'); }
  }

  async copy(content: string): Promise<void> { await navigator.clipboard.writeText(content); }

  showDate(index: number): boolean {
    const items = this.messages();
    return index === 0 || items[index - 1].createdAt.slice(0, 10) !== items[index].createdAt.slice(0, 10);
  }

  dateLabel(value: string): string {
    const day = value.slice(0, 10);
    const today = new Date().toISOString().slice(0, 10);
    const yesterday = new Date(Date.now() - 86400000).toISOString().slice(0, 10);
    return day === today ? 'Aujourd’hui' : day === yesterday ? 'Hier' : new Date(value).toLocaleDateString('fr-FR', { day: 'numeric', month: 'long', year: 'numeric' });
  }

  scrollToBottom(): void {
    const area = this.messageList?.nativeElement;
    if (area) area.scrollTop = area.scrollHeight;
  }

  private upsert(message: TelegramMessage): void {
    const area = this.messageList?.nativeElement;
    const atBottom = !!area && area.scrollHeight - area.scrollTop - area.clientHeight < 90;
    this.messages.update(items => [...new Map([...items, message].map(item => [item.id, item])).values()]
      .sort((a, b) => a.createdAt.localeCompare(b.createdAt)));
    if (atBottom) setTimeout(() => this.scrollToBottom());
  }

  private startStream(): void {
    if (this.streamAbort || this.destroyed) return;
    const abort = new AbortController();
    this.streamAbort = abort;
    this.chat.listen(abort.signal, (name, data) => {
      if (name === 'message') {
        try { this.upsert(JSON.parse(data) as TelegramMessage); } catch { /* malformed event */ }
      } else if (name === 'typing') this.typing.set(data === 'true');
    }).then(() => {
      if (!abort.signal.aborted) this.scheduleReconnect();
    }).catch(() => {
      if (!abort.signal.aborted) this.scheduleReconnect();
    }).finally(() => { this.connected.set(false); if (this.streamAbort === abort) this.streamAbort = null; });
    this.connected.set(true);
  }

  private scheduleReconnect(): void {
    this.connected.set(false);
    this.streamAbort = null;
    if (this.destroyed || !this.started) return;
    this.reconnectTimer = setTimeout(() => {
      void this.loadMessages();
      this.startStream();
    }, this.retryDelay);
    this.retryDelay = Math.min(this.retryDelay * 2, 30000);
  }

  private stopStream(): void {
    this.streamAbort?.abort();
    this.streamAbort = null;
    if (this.reconnectTimer) clearTimeout(this.reconnectTimer);
    this.reconnectTimer = null;
    this.connected.set(false);
  }

  async toggleAlerts(): Promise<void> {
    try { this.alertEnabled.set((await firstValueFrom(this.api.setTelegramAlerts(!this.alertEnabled()))).enabled); }
    catch { this.error.set('Impossible de modifier les alertes Telegram.'); }
  }

}
