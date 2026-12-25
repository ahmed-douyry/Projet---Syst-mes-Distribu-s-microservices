import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { AuthSession } from './auth-session';

export interface TelegramMessage {
  id: string;
  source: 'WEB' | 'TELEGRAM';
  sender: 'USER' | 'ASSISTANT';
  content: string;
  status: 'PROCESSING' | 'SENT' | 'FAILED';
  createdAt: string;
}

@Injectable({ providedIn: 'root' })
export class TelegramConversationApi {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthSession);
  private readonly base = environment.apiBaseUrl + '/EBANK-BOOT/api/telegram';

  messages(before?: string): Observable<TelegramMessage[]> {
    return this.http.get<TelegramMessage[]>(this.base + '/conversation/messages', {
      params: before ? new HttpParams().set('before', before) : undefined,
    });
  }

  send(content: string, correlationId: string): Observable<TelegramMessage> {
    return this.http.post<TelegramMessage>(this.base + '/conversation/messages', { content, correlationId });
  }

  unlink(): Observable<void> { return this.http.delete<void>(this.base + '/link'); }

  async listen(signal: AbortSignal, onEvent: (name: string, data: string) => void): Promise<void> {
    const token = await this.auth.token();
    if (!token || signal.aborted) throw new Error('Session expirée');
    const response = await fetch(this.base + '/conversation/events', {
      headers: { Authorization: `Bearer ${token}`, Accept: 'text/event-stream' }, signal,
    });
    if (!response.ok || !response.body) throw new Error('Flux indisponible');
    const reader = response.body.getReader();
    const decoder = new TextDecoder();
    let buffer = '';
    while (!signal.aborted) {
      const { done, value } = await reader.read();
      if (done) break;
      buffer += decoder.decode(value, { stream: true }).replace(/\r/g, '');
      let boundary = buffer.indexOf('\n\n');
      while (boundary >= 0) {
        const frame = buffer.slice(0, boundary);
        buffer = buffer.slice(boundary + 2);
        const name = frame.match(/^event: ?(.+)$/m)?.[1] ?? 'message';
        const data = frame.split('\n').filter(line => line.startsWith('data:')).map(line => line.slice(5).trimStart()).join('\n');
        if (data) onEvent(name, data);
        boundary = buffer.indexOf('\n\n');
      }
    }
  }
}
