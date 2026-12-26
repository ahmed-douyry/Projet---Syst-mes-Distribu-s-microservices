import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { AccountsApi } from '../services/accounts-api';
import { ProfileApi } from '../services/profile-api';
import { AdminPage } from './admin';

describe('AdminPage', () => {
  const accountsApi = {
    listForAdmin: vi.fn(() => of([{id:'account-1',accountNumber:'DEMO-1',type:'CURRENT_ACCOUNT',balance:0,currency:'MAD',status:'ACTIVE'}])),
    businessRules: vi.fn(() => of([{key:'max-accounts-per-client',value:'5',updatedBy:'system',updatedAt:'2026-01-01T00:00:00Z'}])),
    adminAudit: vi.fn(() => of([])),
    failedOutbox: vi.fn(() => of([])),
    setAccountStatus: vi.fn(() => of({})),
    updateBusinessRule: vi.fn((key,value) => of({key,value,updatedBy:'admin',updatedAt:'2026-01-01T00:00:00Z'}))
  };
  const profileApi = {failedKycOutbox:vi.fn(()=>of([])),retryKycOutbox:vi.fn(()=>of({}))};

  beforeEach(async () => {
    vi.clearAllMocks();
    await TestBed.configureTestingModule({imports:[AdminPage],providers:[{provide:AccountsApi,useValue:accountsApi},{provide:ProfileApi,useValue:profileApi}]}).compileComponents();
  });

  it('loads live accounts and business rules', async () => {
    const fixture=TestBed.createComponent(AdminPage);fixture.detectChanges();await fixture.whenStable();fixture.detectChanges();
    await fixture.componentInstance.load();
    fixture.detectChanges();
    expect(fixture.componentInstance.accounts()).toHaveLength(1);
    expect(fixture.componentInstance.rules()[0].value).toBe('5');
    expect(fixture.nativeElement.textContent).toContain('DEMO-1');
  });

  it('saves a business rule through the API', async () => {
    const fixture=TestBed.createComponent(AdminPage);fixture.detectChanges();await fixture.whenStable();
    await fixture.componentInstance.load();
    await fixture.componentInstance.saveRule(fixture.componentInstance.rules()[0],'7');
    expect(accountsApi.updateBusinessRule).toHaveBeenCalledWith('max-accounts-per-client','7');
    expect(fixture.componentInstance.rules()[0].value).toBe('7');
  });
});
