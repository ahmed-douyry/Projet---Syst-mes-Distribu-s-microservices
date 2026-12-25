import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Account } from '../model/accounts.mode';
import { environment } from '../../environments/environment';

export interface AccountOpeningRequest {
  id: string; type: 'CURRENT_ACCOUNT' | 'SAVING_ACCOUNT'; currency: 'MAD' | 'EUR' | 'USD';
  status: 'PENDING' | 'APPROVED' | 'REJECTED' | 'CANCELLED'; reason?: string;
  accountId?: string; accountNumber?: string; createdAt: string;
}
export interface ReviewOpening extends AccountOpeningRequest { ownerSubject?:string; }

@Injectable({ providedIn: 'root' })
export class AccountsApi {
  private readonly http = inject(HttpClient);

  list(): Observable<Account[]> {
    return this.http.get<Account[]>(environment.apiBaseUrl + '/EBANK-SERVICE/bankAccounts/mine');
  }
  listForAdmin():Observable<Account[]>{return this.http.get<Account[]>(environment.apiBaseUrl+'/EBANK-SERVICE/bankAccounts');}
  setAccountStatus(id:string,status:'ACTIVE'|'SUSPENDED'|'BLOCKED'|'CLOSED'):Observable<Account>{return this.http.patch<Account>(environment.apiBaseUrl+`/EBANK-SERVICE/bankAccounts/${encodeURIComponent(id)}/status`,{status});}
  myRequests(): Observable<AccountOpeningRequest[]> {
    return this.http.get<AccountOpeningRequest[]>(environment.apiBaseUrl + '/EBANK-SERVICE/account-requests/mine');
  }
  requestOpening(type: AccountOpeningRequest['type'], currency: AccountOpeningRequest['currency'] = 'MAD'): Observable<AccountOpeningRequest> {
    return this.http.post<AccountOpeningRequest>(environment.apiBaseUrl + '/EBANK-SERVICE/account-requests', {type, currency}, {headers: {'Idempotency-Key': crypto.randomUUID()}});
  }
  cancelRequest(id: string): Observable<AccountOpeningRequest> {
    return this.http.post<AccountOpeningRequest>(environment.apiBaseUrl + `/EBANK-SERVICE/account-requests/${encodeURIComponent(id)}/cancel`, {});
  }
  ribPdf(id:string):Observable<Blob>{return this.http.get(environment.apiBaseUrl+`/EBANK-SERVICE/bankAccounts/mine/${encodeURIComponent(id)}/rib.pdf`,{responseType:'blob'});}
  pendingForAdvisor():Observable<ReviewOpening[]>{return this.http.get<ReviewOpening[]>(environment.apiBaseUrl+'/EBANK-SERVICE/account-requests/pending');}
  decideOpening(id:string,status:'APPROVED'|'REJECTED',reason?:string):Observable<ReviewOpening>{return this.http.post<ReviewOpening>(environment.apiBaseUrl+`/EBANK-SERVICE/account-requests/${encodeURIComponent(id)}/decision`,{status,reason});}
}
