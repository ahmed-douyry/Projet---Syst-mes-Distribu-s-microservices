import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';
import { Observable } from 'rxjs';
import { OutboxFailure } from './accounts-api';
export interface Profile {id:number;keycloakSubject:string;firstName:string;lastName:string;email:string;phoneNumber:string;dateOfBirth:string;address:string;identityDocumentType:string;kycStatus:'NOT_STARTED'|'PENDING'|'VERIFIED'|'REJECTED';}
export interface KycReview extends Profile {}
export interface KycDecision {id:string;customerId:number;actorSubject:string;action:string;oldStatus:string;newStatus:string;reason?:string;correlationId:string;createdAt:string;}
@Injectable({providedIn:'root'}) export class ProfileApi {
 private http=inject(HttpClient); private url=environment.apiBaseUrl+'/CUSTOMER-SERVICE';
 me():Observable<Profile>{return this.http.get<Profile>(this.url+'/profile/me');}
 update(value:Partial<Profile>):Observable<Profile>{return this.http.put<Profile>(this.url+'/profile/me',value);}
 submitKyc(identityDocumentType:string,identityDocumentNumber:string):Observable<Profile>{return this.http.post<Profile>(this.url+'/profile/me/kyc',{identityDocumentType,identityDocumentNumber});}
 pendingKyc():Observable<KycReview[]>{return this.http.get<KycReview[]>(this.url+'/kyc/pending');}
 recentKyc():Observable<KycReview[]>{return this.http.get<KycReview[]>(this.url+'/kyc/recent');}
 kycHistory(id:number):Observable<KycDecision[]>{return this.http.get<KycDecision[]>(this.url+`/customers/${id}/kyc/history`);}
 customerBySubject(subject:string):Observable<Profile>{return this.http.get<Profile>(this.url+`/customers/by-subject/${encodeURIComponent(subject)}`);}
 failedKycOutbox():Observable<OutboxFailure[]>{return this.http.get<OutboxFailure[]>(this.url+'/admin/outbox/failed');}
 retryKycOutbox(id:string):Observable<OutboxFailure>{return this.http.post<OutboxFailure>(this.url+`/admin/outbox/${encodeURIComponent(id)}/retry`,{});}
 decideKyc(id:number,status:'VERIFIED'|'REJECTED',reason?:string):Observable<KycReview>{return this.http.post<KycReview>(this.url+`/customers/${id}/kyc/decision`,{status,reason});}
 myKycHistory():Observable<KycDecision[]>{return this.http.get<KycDecision[]>(this.url+'/profile/me/kyc/history');}
}
