import { Component, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { PreferencesService } from './core/services/preferences.service';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet],
  template: '<router-outlet />',
})
export class App {
  // Instancie le service des le demarrage pour appliquer taille du texte et theme memorises.
  private readonly preferences = inject(PreferencesService);
}
