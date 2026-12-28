import { Pipe, PipeTransform, inject } from '@angular/core';
import { CurrentUserService } from '../../core/services/current-user.service';

/**
 * Texte vu par un proche, un professionnel ou l'admin qui consulte la page d'un(e) retraité(e) :
 * « Mes repas » devient « Ses repas », car ce ne sont pas les données de la personne connectée.
 * Pour la personne retraitée elle-même, le texte reste inchangé.
 *
 *   {{ 'Mes repas d’aujourd’hui' | viewerText }}           -> Ses repas d’aujourd’hui
 *   {{ 'Votre résumé du jour' | viewerText: 'Son résumé du jour' }}  (texte donné tel quel)
 *
 * Sans texte de remplacement, seul le premier mot change : Mon -> Son, Ma -> Sa, Mes/Vos -> Ses.
 * « Votre » dépend du genre du mot suivant : donner alors le texte de remplacement.
 */
@Pipe({ name: 'viewerText' })
export class ViewerTextPipe implements PipeTransform {
  private readonly viewer = inject(CurrentUserService).viewsFollowedSenior();

  transform(text: string, replacement?: string): string {
    if (!this.viewer) return text;
    return replacement ?? thirdPerson(text);
  }
}

const FIRST_WORD: Record<string, string> = { Mon: 'Son', Ma: 'Sa', Mes: 'Ses', Vos: 'Ses' };

/** Met le premier possessif à la troisième personne : « Mon activité » -> « Son activité ». */
export function thirdPerson(text: string): string {
  return text.replace(/^(Mon|Ma|Mes|Vos)(?=\s)/, (word) => FIRST_WORD[word]);
}
