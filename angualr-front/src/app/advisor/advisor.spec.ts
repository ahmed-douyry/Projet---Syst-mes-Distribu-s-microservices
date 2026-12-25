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
    http.expectOne('http://localhost:9999/EBANK-SERVICE/account-requests/pending').flush([]);
    http.expectOne('http://localhost:9999/CUSTOMER-SERVICE/kyc/pending').flush([]);
    await fixture.whenStable();
    const advisor = fixture.componentInstance;
    expect([advisor.pendingCount(), advisor.acceptedCount(), advisor.rejectedCount()]).toEqual([1, 1, 1]);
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
