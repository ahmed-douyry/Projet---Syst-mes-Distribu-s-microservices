import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { HttpClient, HttpEventType } from '@angular/common/http';
import { catchError, filter, finalize, firstValueFrom, map, Observable, of, startWith } from 'rxjs';
import { AsyncPipe } from '@angular/common';
import { MarkdownComponent } from 'ngx-markdown';
import { parseSpringSse } from './spring-sse';
import { environment } from '../../environments/environment';
import { AuthSession } from '../services/auth-session';
import { CreditApi } from '../services/credit-api';
import { Telegram } from '../telegram/telegram';

interface ChatResponse {
  type: 'sent' | 'download' | 'response' | 'error';
  content: string;
}

@Component({
  selector: 'app-bootui',
  imports: [FormsModule, AsyncPipe, MarkdownComponent, Telegram],
  templateUrl: './bootui.html',
  styleUrl: './bootui.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Bootui implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthSession);
  private readonly credit = inject(CreditApi);
  readonly linkedConversation = signal(false);
  readonly query = signal('');
  readonly submittedQuery = signal('');
  readonly pending = signal(false);
  response$: Observable<ChatResponse> | null = null;

  async ngOnInit(): Promise<void> {
    if (!this.auth.enabled || !this.auth.isClient()) return;
    try {
      this.linkedConversation.set((await firstValueFrom(this.credit.telegramStatus())).linked);
    } catch { /* The web assistant remains available when link status cannot be loaded. */ }
  }

  askAgent(): void {
    this.ask(false);
  }
  askAgentStream(): void {
    this.ask(true);
  }
  useSuggestion(question: string): void {
    this.query.set(question);
  }

  private ask(stream: boolean): void {
    const query = this.query().trim();
    if (!query || this.pending()) return;
    this.submittedQuery.set(query);
    this.query.set('');
    this.pending.set(true);
    const url = environment.apiBaseUrl + '/EBANK-BOOT/' + (stream ? 'chatStream' : 'chat') + '?query=' + encodeURIComponent(query);
    const response: Observable<ChatResponse> = stream
      ? this.http.get(url, { responseType: 'text', observe: 'events', reportProgress: true }).pipe(
          filter(
            (event) =>
              event.type === HttpEventType.Response ||
              (event.type === HttpEventType.DownloadProgress &&
                typeof event.partialText === 'string'),
          ),
          map((event) => {
            if (event.type === HttpEventType.Response) {
              return { type: 'response', content: parseSpringSse(event.body ?? '') };
            }
            return {
              type: 'download',
              content:
                event.type === HttpEventType.DownloadProgress
                  ? parseSpringSse(event.partialText ?? '')
                  : '',
            };
          }),
        )
      : this.http
          .get(url, { responseType: 'text' })
          .pipe(map((content) => ({ type: 'response', content })));
    this.response$ = response.pipe(
      startWith({ type: 'sent', content: '' } as ChatResponse),
      catchError(() =>
        of<ChatResponse>({
          type: 'error',
          content: 'La réponse n’a pas pu être chargée. Réessayez dans quelques instants.',
        }),
      ),
      finalize(() => this.pending.set(false)),
    );
  }
}
