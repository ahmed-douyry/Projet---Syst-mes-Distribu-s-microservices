import { signal } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthSession } from './auth-session';
import { NotificationsStore } from './notifications-store';

describe('NotificationsStore', () => {
  it('shouldShareTheServerUnreadCountAndUpdateAfterReading', async () => {
    await TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(),
        { provide: AuthSession, useValue: { authenticated: signal(false), isClient: signal(false), token: async () => null } },
      ],
    }).compileComponents();
    const store = TestBed.inject(NotificationsStore);
    const http = TestBed.inject(HttpTestingController);
    TestBed.tick();
    const base = 'http://localhost:9999/EBANK-BOOT/api/notifications';

    const initial = store.load();
    http.expectOne(base + '/mine').flush([{ id: 'id-1', reference: 'CR-1', decision: 'ACCEPTED',
      message: 'Décision disponible', createdAt: '2026-12-25T10:00:00Z', readAt: null }]);
    http.expectOne(base + '/unread-count').flush({ unread: 3 });
    await initial;
    expect(store.items()).toHaveLength(1);
    expect(store.unread()).toBe(3);

    const read = store.markRead('id-1');
    const patch = http.expectOne(base + '/id-1/read');
    expect(patch.request.method).toBe('PATCH');
    patch.flush(null);
    await Promise.resolve();
    http.expectOne(base + '/mine').flush([]);
    http.expectOne(base + '/unread-count').flush({ unread: 2 });
    await read;
    expect(store.unread()).toBe(2);
    http.verify();
  });
});
