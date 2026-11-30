import { DOCUMENT } from '@angular/common';
import { Injectable, effect, inject, signal } from '@angular/core';

export type TextSize = 'normal' | 'large' | 'larger';
export type Theme = 'light' | 'dark';

const STORAGE_KEY = 'wellnest.preferences';

/**
 * Preferences d'affichage (taille du texte, mode sombre), memorisees dans le navigateur
 * et appliquees sur <html> via les attributs data-text-size et data-theme (voir styles.scss).
 */
@Injectable({ providedIn: 'root' })
export class PreferencesService {
  private readonly document = inject(DOCUMENT);

  readonly textSize = signal<TextSize>('normal');
  readonly theme = signal<Theme>('light');

  constructor() {
    this.restore();
    effect(() => {
      const root = this.document.documentElement;
      root.dataset['textSize'] = this.textSize();
      root.dataset['theme'] = this.theme();
      this.save();
    });
  }

  setTextSize(size: TextSize): void {
    this.textSize.set(size);
  }

  toggleTheme(): void {
    this.theme.update((t) => (t === 'light' ? 'dark' : 'light'));
  }

  private restore(): void {
    try {
      const saved = JSON.parse(localStorage.getItem(STORAGE_KEY) ?? '{}');
      if (['normal', 'large', 'larger'].includes(saved.textSize)) this.textSize.set(saved.textSize);
      if (['light', 'dark'].includes(saved.theme)) this.theme.set(saved.theme);
    } catch {
      // Stockage indisponible (navigation privee...) : valeurs par defaut.
    }
  }

  private save(): void {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify({ textSize: this.textSize(), theme: this.theme() }));
    } catch {
      // Sans stockage, les preferences valent pour la session uniquement.
    }
  }
}
