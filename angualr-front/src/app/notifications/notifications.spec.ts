import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { NotificationsStore } from '../services/notifications-store';
import { Notifications } from './notifications';

describe('Notifications', () => {
  const store = {items:signal([]),unread:signal(0),state:signal('ready'),markRead:vi.fn().mockResolvedValue(undefined),markAllRead:vi.fn(),load:vi.fn()};
  const router = {navigate:vi.fn().mockResolvedValue(true)};
  beforeEach(async()=>{vi.clearAllMocks();await TestBed.configureTestingModule({imports:[Notifications],providers:[{provide:NotificationsStore,useValue:store},{provide:Router,useValue:router}]}).compileComponents();});

  it('labels and routes KYC notifications to the client profile', async()=>{
    const component=TestBed.createComponent(Notifications).componentInstance;
    expect(component.title('KycApproved')).toBe('Identité vérifiée');
    await component.open({id:'event-1',reference:'customer-1',message:'Validé',createdAt:'2026-12-25T10:00:00Z',decision:'KycApproved'});
    expect(store.markRead).toHaveBeenCalledWith('event-1');
    expect(router.navigate).toHaveBeenCalledWith(['/profile']);
  });
});
