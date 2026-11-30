import { ChangeDetectionStrategy, Component, inject, OnDestroy } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { CurrentUserService } from '../../../core/services/current-user.service';
import { PreferencesService, TextSize } from '../../../core/services/preferences.service';
import { Icon, ProgressBar, SimulatedBadge, StatCard } from '../../../shared/ui';
import { fullDate } from '../../../shared/utils/dates';
import { HomeDataService } from '../data-access/home.data';

/** Maquette 01 : accueil, resume du jour et cartes « Aujourd'hui ». */
@Component({
  selector: 'wn-home-page',
  imports: [RouterLink, Icon, StatCard, ProgressBar, SimulatedBadge],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './home-page.html',
  styleUrl: './home-page.scss',
})
export class HomePage implements OnDestroy {
  private readonly user = inject(CurrentUserService);
  protected readonly preferences = inject(PreferencesService);
  protected readonly summary = toSignal(inject(HomeDataService).load());

  protected readonly greeting = `${new Date().getHours() >= 18 ? 'Bonsoir' : 'Bonjour'} ${this.user.firstName()}`;
  protected readonly date = capitalize(fullDate(new Date()));
  protected readonly sizes: { value: TextSize; label: string; name: string }[] = [
    { value: 'normal', label: 'A', name: 'Texte normal' },
    { value: 'large', label: 'A+', name: 'Texte grand' },
    { value: 'larger', label: 'A++', name: 'Texte très grand' },
  ];
  protected readonly canSpeak = typeof window !== 'undefined' && 'speechSynthesis' in window;

  protected glassList(count: number): number[] {
    return Array.from({ length: count }, (_, i) => i);
  }

  /** « Ecouter » : lecture a voix haute du resume (synthese vocale du navigateur). */
  protected speak(text: string): void {
    if (!this.canSpeak) return;
    speechSynthesis.cancel();
    const utterance = new SpeechSynthesisUtterance(text);
    utterance.lang = 'fr-FR';
    utterance.rate = 0.9;
    speechSynthesis.speak(utterance);
  }

  ngOnDestroy(): void {
    if (this.canSpeak) speechSynthesis.cancel();
  }
}

function capitalize(text: string): string {
  return text.charAt(0).toUpperCase() + text.slice(1);
}
