import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { BankNotification } from '../model/credit.model';

@Injectable({ providedIn: 'root' })
export class NotificationsApi {
  private readonly http = inject(HttpClient);
  private readonly base = environment.apiBaseUrl + '/EBANK-BOOT/api/notifications';

  mine(): Observable<BankNotification[]> {
    return this.http.get<BankNotification[]>(this.base + '/mine');
  }
  unreadCount(): Observable<{ unread: number }> { return this.http.get<{ unread: number }>(this.base + '/unread-count'); }
  markRead(id: string): Observable<void> { return this.http.patch<void>(this.base + '/' + encodeURIComponent(id) + '/read', {}); }
  markAllRead(): Observable<void> { return this.http.post<void>(this.base + '/read-all', {}); }
}
