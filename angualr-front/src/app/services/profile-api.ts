import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';
import { Observable } from 'rxjs';
export interface Profile {id:number;keycloakSubject:string;firstName:string;lastName:string;email:string;phoneNumber:string;dateOfBirth:string;address:string;identityDocumentType:string;kycStatus:'NOT_STARTED'|'PENDING'|'VERIFIED'|'REJECTED';}
export interface KycReview extends Profile {}
@Injectable({providedIn:'root'}) export class ProfileApi {
 private http=inject(HttpClient); private url=environment.apiBaseUrl+'/CUSTOMER-SERVICE';
 me():Observable<Profile>{return this.http.get<Profile>(this.url+'/profile/me');}
 update(value:Partial<Profile>):Observable<Profile>{return this.http.put<Profile>(this.url+'/profile/me',value);}
 submitKyc(identityDocumentType:string,identityDocumentNumber:string):Observable<Profile>{return this.http.post<Profile>(this.url+'/profile/me/kyc',{identityDocumentType,identityDocumentNumber});}
 pendingKyc():Observable<KycReview[]>{return this.http.get<KycReview[]>(this.url+'/kyc/pending');}
 decideKyc(id:number,status:'VERIFIED'|'REJECTED',reason?:string):Observable<KycReview>{return this.http.post<KycReview>(this.url+`/customers/${id}/kyc/decision`,{status,reason});}
}
