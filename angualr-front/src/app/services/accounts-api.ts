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
export interface OpeningDecision {id:string;actorSubject:string;action:string;oldStatus:string;newStatus:string;reason?:string;correlationId:string;createdAt:string;}
export interface BankAccountAudit {id:string;accountId:string;actorSubject:string;action:string;oldStatus:string;newStatus:string;reason?:string;correlationId:string;createdAt:string;}
export interface BusinessRule {key:string;value:string;updatedBy:string;updatedAt:string;}
export interface OutboxFailure {id:string;eventType:string;aggregateId:string;subject:string;attempts:number;createdAt:string;lastError?:string;publishedAt?:string;}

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
  recentForAdvisor():Observable<ReviewOpening[]>{return this.http.get<ReviewOpening[]>(environment.apiBaseUrl+'/EBANK-SERVICE/account-requests/recent');}
  decideOpening(id:string,status:'APPROVED'|'REJECTED',reason?:string):Observable<ReviewOpening>{return this.http.post<ReviewOpening>(environment.apiBaseUrl+`/EBANK-SERVICE/account-requests/${encodeURIComponent(id)}/decision`,{status,reason});}
  openingHistory(id:string):Observable<OpeningDecision[]>{return this.http.get<OpeningDecision[]>(environment.apiBaseUrl+`/EBANK-SERVICE/account-requests/${encodeURIComponent(id)}/history`);}
  adminAudit():Observable<BankAccountAudit[]>{return this.http.get<BankAccountAudit[]>(environment.apiBaseUrl+'/EBANK-SERVICE/bankAccounts/admin/audit');}
  businessRules():Observable<BusinessRule[]>{return this.http.get<BusinessRule[]>(environment.apiBaseUrl+'/EBANK-SERVICE/bankAccounts/admin/rules');}
  updateBusinessRule(key:string,value:string):Observable<BusinessRule>{return this.http.put<BusinessRule>(environment.apiBaseUrl+`/EBANK-SERVICE/bankAccounts/admin/rules/${encodeURIComponent(key)}`,{value});}
  failedOutbox():Observable<OutboxFailure[]>{return this.http.get<OutboxFailure[]>(environment.apiBaseUrl+'/EBANK-SERVICE/bankAccounts/admin/outbox/failed');}
  retryOutbox(id:string):Observable<OutboxFailure>{return this.http.post<OutboxFailure>(environment.apiBaseUrl+`/EBANK-SERVICE/bankAccounts/admin/outbox/${encodeURIComponent(id)}/retry`,{});}
}
