import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { Telegram } from './telegram';
import { CreditApi } from '../services/credit-api';
import { TelegramConversationApi } from '../services/telegram-conversation-api';

describe('Telegram', () => {
  it('shows the linked account and loads its conversation', async () => {
    const credit = { telegramStatus: vi.fn(() => of({ linked: true, username: 'ahmed' })) };
    const conversation = { messages: vi.fn(() => of([])), listen: vi.fn(() => new Promise<void>(() => {})) };
    TestBed.configureTestingModule({ providers: [
      { provide: CreditApi, useValue: credit },
      { provide: TelegramConversationApi, useValue: conversation },
    ] });
    const component = TestBed.runInInjectionContext(() => new Telegram());
    await component.load();
    expect(component.status()?.linked).toBe(true);
    expect(conversation.messages).toHaveBeenCalledOnce();
    component.ngOnDestroy();
  });

  it('keeps the linking view when no account is associated', async () => {
    const credit = { telegramStatus: vi.fn(() => of({ linked: false })) };
    const conversation = { messages: vi.fn(), listen: vi.fn() };
    TestBed.configureTestingModule({ providers: [
      { provide: CreditApi, useValue: credit },
      { provide: TelegramConversationApi, useValue: conversation },
    ] });
    const component = TestBed.runInInjectionContext(() => new Telegram());
    await component.load();
    expect(component.status()?.linked).toBe(false);
    expect(conversation.messages).not.toHaveBeenCalled();
    component.ngOnDestroy();
  });
});
