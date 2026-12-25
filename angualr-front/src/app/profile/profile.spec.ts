import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ComponentFixture } from '@angular/core/testing';
import { Profile } from '../services/profile-api';
import { environment } from '../../environments/environment';
import { ProfilePage } from './profile';

const base = environment.apiBaseUrl;
const completeProfile: Profile = {
  id: 17,
  keycloakSubject: 'demo-client-subject',
  firstName: 'Amina',
  lastName: 'Test',
  email: 'amina@example.test',
  phoneNumber: '+212600000111',
  dateOfBirth: '1998-04-12',
  address: 'Casablanca, Maroc',
  identityDocumentType: 'CIN',
  kycStatus: 'VERIFIED',
};

async function createPage(kycStatus: Profile['kycStatus']): Promise<{ page: ProfilePage; fixture: ComponentFixture<ProfilePage>; http: HttpTestingController }> {
  await TestBed.configureTestingModule({
    imports: [ProfilePage],
    providers: [provideHttpClient(), provideHttpClientTesting()],
  }).compileComponents();
  const fixture = TestBed.createComponent(ProfilePage);
  const http = TestBed.inject(HttpTestingController);
  fixture.detectChanges();
  http.expectOne(`${base}/CUSTOMER-SERVICE/profile/me`).flush({ ...completeProfile, kycStatus });
  await Promise.resolve();
  http.expectOne(`${base}/EBANK-SERVICE/account-requests/mine`).flush([]);
  http.expectOne(`${base}/CUSTOMER-SERVICE/profile/me/kyc/history`).flush([]);
  await fixture.whenStable();
  await Promise.resolve();
  await Promise.resolve();
  await Promise.resolve();
  fixture.detectChanges();
  return { page: fixture.componentInstance, fixture, http };
}

describe('ProfilePage account opening stepper', () => {

  it('shouldGuideEligibleCustomerThroughAllReviewSteps', async () => {
    const { page, fixture } = await createPage('VERIFIED');
    expect(page.profileComplete()).toBe(true);
    expect(fixture.nativeElement.querySelectorAll('.stepper li').length).toBe(6);
    expect(fixture.nativeElement.querySelector('[role="progressbar"]').getAttribute('aria-valuenow')).toBe('1');

    page.nextOpeningStep();
    page.nextOpeningStep();
    page.nextOpeningStep();
    page.nextOpeningStep();
    fixture.detectChanges();
    expect(page.openingStep()).toBe(5);
    expect(fixture.nativeElement.textContent).toContain('Solde initial');
    TestBed.inject(HttpTestingController).verify();
  });

  it('shouldBlockOpeningWhenKycIsNotVerified', async () => {
    const { page, fixture } = await createPage('PENDING');
    page.nextOpeningStep();
    page.nextOpeningStep();
    expect(page.openingStep()).toBe(3);
    page.nextOpeningStep();
    fixture.detectChanges();
    expect(page.openingStep()).toBe(3);
    expect(fixture.nativeElement.textContent).toContain('Un profil complet et un KYC validé sont requis.');
    TestBed.inject(HttpTestingController).verify();
  });
});
