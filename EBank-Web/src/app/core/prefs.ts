import { Injectable, signal } from '@angular/core';

const THEME_KEY = 'e-bank-appearance';

@Injectable({ providedIn: 'root' })
export class Prefs {
  readonly dark = signal(readTheme() !== 'light');
  readonly hidden = signal(false);

  constructor() {
    this.apply();
  }

  toggleTheme() {
    this.dark.update(dark => !dark);
    this.apply();
    try { localStorage.setItem(THEME_KEY, this.dark() ? 'dark' : 'light'); } catch { }
  }

  toggleHidden() {
    this.hidden.update(hidden => !hidden);
  }

  private apply() {
    document.documentElement.dataset['theme'] = this.dark() ? 'dark' : 'light';
    document.querySelector('meta[name="theme-color"]')?.setAttribute('content', this.dark() ? '#09090b' : '#f5f7fc');
  }
}

function readTheme(): string | null {
  try { return localStorage.getItem(THEME_KEY); } catch { return null; }
}
