import { TestBed } from '@angular/core/testing';
import { Theme } from './theme';

describe('Theme', () => {
  beforeEach(() => {
    localStorage.removeItem('ebank-theme');
    document.documentElement.classList.remove('dark');
    TestBed.resetTestingModule();
    vi.unstubAllGlobals();
  });

  it('shouldDefaultToLightWithoutFollowingSystemPreference', () => {
    const matchMedia = vi.fn(() => ({ matches: true }) as MediaQueryList);
    vi.stubGlobal('matchMedia', matchMedia);
    TestBed.configureTestingModule({ providers: [Theme] });
    const theme = TestBed.inject(Theme);
    TestBed.tick();

    expect(theme.dark()).toBe(false);
    expect(document.documentElement.classList.contains('dark')).toBe(false);
    expect(localStorage.getItem('ebank-theme')).toBe('light');
    expect(matchMedia).not.toHaveBeenCalled();

  });

  it('shouldRestoreAnExplicitDarkPreference', () => {
    localStorage.setItem('ebank-theme', 'dark');
    TestBed.configureTestingModule({ providers: [Theme] });

    const theme = TestBed.inject(Theme);
    TestBed.tick();

    expect(theme.dark()).toBe(true);
    expect(document.documentElement.classList.contains('dark')).toBe(true);
  });

  it('shouldPersistManualThemeChanges', () => {
    TestBed.configureTestingModule({ providers: [Theme] });
    const theme = TestBed.inject(Theme);
    theme.toggle();
    TestBed.tick();

    expect(theme.dark()).toBe(true);
    expect(localStorage.getItem('ebank-theme')).toBe('dark');
  });
});
