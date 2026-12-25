import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Advisor } from './advisor';
import { CreditApplication } from '../model/credit.model';

registerLocaleData(localeFr);
const endpoint = 'http://localhost:9999/EBANK-BOOT/api/credit-applications';
const requests: CreditApplication[] = [
  { reference: 'A', amount: 1000, durationMonths: 12, status: 'PENDING', channel: 'ANGULAR', clientId: 'client-1', createdAt: '2026-12-01T00:00:00Z' },
  { reference: 'B', amount: 2000, durationMonths: 24, status: 'ACCEPTED', channel: 'TELEGRAM', clientId: 'client-1', createdAt: '2026-12-01T00:00:00Z', decidedAt: '2026-12-03T00:00:00Z', decisionReason: 'Dossier complet' },
  { reference: 'C', amount: 3000, durationMonths: 36, status: 'REJECTED', channel: 'ANGULAR', clientId: 'client-2', createdAt: '2026-12-02T00:00:00Z', decidedAt: '2026-12-03T00:00:00Z', decisionReason: 'Pièce manquante' },
];

describe('Advisor', () => {
  it('shouldComputeMetricsFromBothChannelsAndSubmitAMotivatedDecision', async () => {
    await TestBed.configureTestingModule({
      imports: [Advisor],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    const fixture = TestBed.createComponent(Advisor);
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    http.expectOne(endpoint).flush(requests);
    http.expectOne('http://localhost:9999/EBANK-SERVICE/account-requests/pending').flush([{ id: 'pending-account', type: 'CURRENT_ACCOUNT', currency: 'MAD', status: 'PENDING', createdAt: '2026-12-01T00:00:00Z' }]);
    http.expectOne('http://localhost:9999/CUSTOMER-SERVICE/kyc/pending').flush([{ id: 1, keycloakSubject: 'client-3', firstName: 'Test', lastName: 'User', email: 'test@example.test', phoneNumber: '+212600000000', dateOfBirth: '1998-01-01', address: 'Casablanca', identityDocumentType: 'CIN', kycStatus: 'PENDING' }]);
    http.expectOne('http://localhost:9999/EBANK-SERVICE/account-requests/recent').flush([
      { id: 'approved-account', type: 'CURRENT_ACCOUNT', currency: 'MAD', status: 'APPROVED', createdAt: '2026-12-01T00:00:00Z' },
      { id: 'rejected-account', type: 'SAVING_ACCOUNT', currency: 'MAD', status: 'REJECTED', createdAt: '2026-12-01T00:00:00Z' },
    ]);
    http.expectOne('http://localhost:9999/CUSTOMER-SERVICE/kyc/recent').flush([{ id: 2, keycloakSubject: 'client-4', firstName: 'Other', lastName: 'User', email: 'other@example.test', phoneNumber: '+212600000000', dateOfBirth: '1998-01-01', address: 'Rabat', identityDocumentType: 'CIN', kycStatus: 'REJECTED' }]);
    await fixture.whenStable();
    await Promise.resolve();
    fixture.detectChanges();
    const advisor = fixture.componentInstance;
    expect([advisor.pendingCount(), advisor.acceptedCount(), advisor.rejectedCount()]).toEqual([1, 1, 1]);
    expect(advisor.decisionChart().map(item => item.value)).toEqual([2, 1, 2]);
    expect(advisor.chartHeight(1)).toBe(50);
    expect(fixture.nativeElement.querySelectorAll('.chart-row').length).toBe(3);
    expect(advisor.averageDecisionHours()).toBe(36);
    advisor.updateQuery('TELEGRAM');
    expect(advisor.filtered().map((item) => item.reference)).toEqual(['B']);
    advisor.updateQuery('');

    const dialog = fixture.nativeElement.querySelector('dialog') as HTMLDialogElement;
    dialog.showModal = () => {};
    dialog.close = () => {};
    advisor.openDecision(requests[0], 'ACCEPTED');
    advisor.reason.setValue('Dossier validé');
    const decision = advisor.submitDecision();
    const request = http.expectOne(endpoint + '/A/decision');
    expect(request.request.body).toEqual({ decision: 'ACCEPTED', reason: 'Dossier validé' });
    request.flush({ ...requests[0], status: 'ACCEPTED', decisionReason: 'Dossier validé' });
    await Promise.resolve();
    http.expectOne(endpoint).flush([{ ...requests[0], status: 'ACCEPTED' }, ...requests.slice(1)]);
    await decision;
    expect(advisor.pendingCount()).toBe(0);
    http.verify();
  });
});
