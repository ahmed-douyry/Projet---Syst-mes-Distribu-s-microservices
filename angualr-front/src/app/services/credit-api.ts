import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import {
  CreateCreditRequest,
  CreditApplication,
  CreditDecision,
  TelegramLinkStatus,
  TelegramPairingCode,
  CreditConfig, CreditQuote,
} from '../model/credit.model';

@Injectable({ providedIn: 'root' })
export class CreditApi {
  private readonly http = inject(HttpClient);
  private readonly base = environment.apiBaseUrl + '/EBANK-BOOT/api';
  private readonly telegramBase = environment.apiBaseUrl + '/EBANK-BOOT/api/telegram';

  config(): Observable<CreditConfig> { return this.http.get<CreditConfig>(this.base + '/credit/config'); }
  simulate(request: CreateCreditRequest): Observable<CreditQuote> { return this.http.post<CreditQuote>(this.base + '/credit/simulate', request); }
  detail(reference: string): Observable<CreditApplication> { return this.http.get<CreditApplication>(this.base + '/credit-applications/mine/' + encodeURIComponent(reference)); }

  simulationPdf(request: CreateCreditRequest): Observable<Blob> {
    return this.http.post(this.base + '/credit/simulation.pdf', request, { responseType: 'blob' });
  }

  create(request: CreateCreditRequest): Observable<CreditApplication> {
    return this.http.post<CreditApplication>(this.base + '/credit-applications', request);
  }

  mine(): Observable<CreditApplication[]> {
    return this.http.get<CreditApplication[]>(this.base + '/credit-applications/mine');
  }

  advisorList(from?: string, to?: string): Observable<CreditApplication[]> {
    let params = new HttpParams();
    if (from) params = params.set('from', from);
    if (to) params = params.set('to', to);
    return this.http.get<CreditApplication[]>(this.base + '/credit-applications', { params });
  }

  decide(reference: string, decision: CreditDecision): Observable<CreditApplication> {
    return this.http.post<CreditApplication>(
      this.base + '/credit-applications/' + encodeURIComponent(reference) + '/decision',
      decision,
    );
  }

  telegramStatus(): Observable<TelegramLinkStatus> {
    return this.http.get<TelegramLinkStatus>(this.telegramBase + '/link');
  }
  telegramAvailability(): Observable<{ enabled: boolean; username: string | null }> {
    return this.http.get<{ enabled: boolean; username: string | null }>(this.telegramBase + '/availability');
  }

  refreshTelegramIdentity(): Observable<void> {
    return this.http.post<void>(this.telegramBase + '/link-identity', {});
  }

  createPairingCode(): Observable<TelegramPairingCode> {
    return this.http.post<TelegramPairingCode>(this.telegramBase + '/link-code', {});
  }
  telegramAlerts(): Observable<{ enabled: boolean }> { return this.http.get<{ enabled: boolean }>(this.telegramBase + '/alerts'); }
  setTelegramAlerts(enabled: boolean): Observable<{ enabled: boolean }> { return this.http.put<{ enabled: boolean }>(this.telegramBase + '/alerts', { enabled }); }
}
