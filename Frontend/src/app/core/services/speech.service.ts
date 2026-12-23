import { Injectable, signal } from '@angular/core';

/**
 * Lecture a voix haute (synthese vocale du navigateur, aucun service externe).
 * Utilisee par l'accueil (resume du jour) et par « Mon rapport » (bouton Ecouter).
 */
@Injectable({ providedIn: 'root' })
export class SpeechService {
  readonly supported = typeof window !== 'undefined' && 'speechSynthesis' in window;
  /** true pendant la lecture : le bouton affiche alors « Arreter la lecture ». */
  readonly speaking = signal(false);

  speak(text: string): void {
    if (!this.supported || !text.trim()) return;
    speechSynthesis.cancel();
    const utterance = new SpeechSynthesisUtterance(text);
    utterance.lang = 'fr-FR';
    utterance.rate = 0.9;
    utterance.onend = () => this.speaking.set(false);
    utterance.onerror = () => this.speaking.set(false);
    this.speaking.set(true);
    speechSynthesis.speak(utterance);
  }

  stop(): void {
    if (this.supported) speechSynthesis.cancel();
    this.speaking.set(false);
  }
}
