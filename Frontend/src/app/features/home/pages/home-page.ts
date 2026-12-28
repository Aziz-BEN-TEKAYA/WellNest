import { ChangeDetectionStrategy, Component, inject, OnDestroy } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { CurrentUserService } from '../../../core/services/current-user.service';
import { PreferencesService, TextSize } from '../../../core/services/preferences.service';
import { SpeechService } from '../../../core/services/speech.service';
import { Icon, ProgressBar, StatCard, ViewerTextPipe } from '../../../shared/ui';
import { fullDate } from '../../../shared/utils/dates';
import { HomeDataService } from '../data-access/home.data';

/** Maquette 01 : accueil, resume du jour et cartes « Aujourd'hui ». */
@Component({
  selector: 'wn-home-page',
  imports: [RouterLink, Icon, StatCard, ProgressBar, ViewerTextPipe],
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
  protected readonly speech = inject(SpeechService);

  protected glassList(count: number): number[] {
    return Array.from({ length: count }, (_, i) => i);
  }

  /** « Ecouter » : lecture a voix haute du resume ; un second clic arrete la lecture. */
  protected speak(text: string): void {
    if (this.speech.speaking()) this.speech.stop();
    else this.speech.speak(text);
  }

  ngOnDestroy(): void {
    this.speech.stop();
  }
}

function capitalize(text: string): string {
  return text.charAt(0).toUpperCase() + text.slice(1);
}
