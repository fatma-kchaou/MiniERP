import { Injectable, signal } from '@angular/core';

export type ThemePreference = 'light' | 'dark' | 'system';

@Injectable({ providedIn: 'root' })
export class ThemeService {
  private readonly key = 'minierp-theme';
  private readonly media = window.matchMedia('(prefers-color-scheme: dark)');
  readonly preference = signal<ThemePreference>(this.readPreference());

  constructor() {
    this.apply(this.preference());
    this.media.addEventListener('change', () => {
      if (this.preference() === 'system') this.apply('system');
    });
  }

  setTheme(theme: ThemePreference): void {
    this.preference.set(theme);
    localStorage.setItem(this.key, theme);
    this.apply(theme);
  }

  private readPreference(): ThemePreference {
    const value = localStorage.getItem(this.key);
    return value === 'dark' || value === 'system' ? value : 'light';
  }

  private apply(theme: ThemePreference): void {
    const resolved = theme === 'system' ? (this.media.matches ? 'dark' : 'light') : theme;
    document.documentElement.dataset['theme'] = resolved;
    document.documentElement.dataset['themePreference'] = theme;
    document.documentElement.style.colorScheme = resolved;
  }
}
