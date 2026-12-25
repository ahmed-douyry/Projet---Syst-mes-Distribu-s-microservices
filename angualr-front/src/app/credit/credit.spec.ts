import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { ActivatedRoute, convertToParamMap } from '@angular/router';
import { of } from 'rxjs';
import { NotificationsStore } from '../services/notifications-store';
import { Credit } from './credit';

registerLocaleData(localeFr);
const endpoint = 'http://localhost:9999/EBANK-BOOT/api/credit-applications';

describe('Credit', () => {
  it('shouldUpdateSimulationWhenSliderChanges', async () => {
    await TestBed.configureTestingModule({
      imports: [Credit],
      providers: [provideHttpClient(), provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { queryParamMap: of(convertToParamMap({})), snapshot: { queryParamMap: convertToParamMap({}) } } },
        { provide: NotificationsStore, useValue: { revision: signal(0) } },
      ],
    }).compileComponents();
    const fixture = TestBed.createComponent(Credit);
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    http.expectOne(endpoint + '/mine').flush([]);
    http.expectOne('http://localhost:9999/EBANK-BOOT/api/credit/config').flush({
      minAmount: 5000, maxAmount: 500000, minMonths: 12, maxMonths: 84, annualRate: 4.5, currency: 'MAD',
    });
    fixture.componentInstance.rangeChanged('amount', { target: { value: '50000' } } as unknown as Event);
    fixture.componentInstance.rangeChanged('durationMonths', { target: { value: '36' } } as unknown as Event);
    expect(fixture.componentInstance.form.getRawValue()).toEqual({ amount: 50000, durationMonths: 36 });

    await new Promise(resolve => setTimeout(resolve, 300));
    const request = http.expectOne('http://localhost:9999/EBANK-BOOT/api/credit/simulate');
    expect(request.request.body).toEqual({ amount: 50000, durationMonths: 36 });
    request.flush({ capital: 50000, months: 36, annualRate: 4.5, monthlyPayment: 1487.3,
      totalInterest: 3537.8, totalRepayment: 53537.8, currency: 'MAD', schedule: [] });
    expect(fixture.componentInstance.quote()?.capital).toBe(50000);
    http.verify();
  });

  it('shouldRequireConfirmationAndShowTheCreatedReference', async () => {
    await TestBed.configureTestingModule({
      imports: [Credit],
      providers: [provideHttpClient(), provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { queryParamMap: of(convertToParamMap({})), snapshot: { queryParamMap: convertToParamMap({}) } } },
        { provide: NotificationsStore, useValue: { revision: signal(0) } },
      ],
    }).compileComponents();
    const fixture = TestBed.createComponent(Credit);
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    http.expectOne(endpoint + '/mine').flush([]);
    http.expectOne('http://localhost:9999/EBANK-BOOT/api/credit/config').flush({ minAmount: 5000, maxAmount: 500000, minMonths: 12, maxMonths: 84, annualRate: null, currency: 'MAD' });
    await fixture.whenStable();

    let opened = false;
    const dialog = fixture.nativeElement.querySelector('dialog') as HTMLDialogElement;
    dialog.showModal = () => { opened = true; };
    dialog.close = () => { opened = false; };
    fixture.componentInstance.form.controls.amount.setValue(0);
    fixture.componentInstance.confirmDeposit();
    expect(opened).toBe(false);
    fixture.componentInstance.form.setValue({ amount: 50_000, durationMonths: 36 });
    fixture.componentInstance.confirmDeposit();
    expect(opened).toBe(true);

    const submission = fixture.componentInstance.submit();
    const request = http.expectOne(endpoint);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ amount: 50_000, durationMonths: 36 });
    request.flush({
      reference: 'CR-2026-001', amount: 50_000, durationMonths: 36,
      status: 'PENDING', channel: 'ANGULAR', createdAt: '2026-12-24T10:00:00Z',
    });
    await Promise.resolve();
    http.expectOne(endpoint + '/mine').flush([]);
    await submission;
    expect(opened).toBe(false);
    expect(fixture.componentInstance.submittedRef()).toBe('CR-2026-001');
    http.verify();
  });
});
