import { Injectable } from '@angular/core';
import { Observable, of } from 'rxjs';
import { BarDatum, IconName } from '../../../shared/ui';

export interface MoodOption {
  value: string;
  label: string;
  icon: IconName;
}

export interface Relaxation {
  title: string;
  details: string;
  action: string;
  primary: boolean;
}

export interface SleepWellness {
  moods: MoodOption[];
  stressLevels: { value: string; label: string }[];
  lastNight: { duration: string; caption: string; bedtime: string; bedtimeCaption: string; quality: string; qualityCaption: string };
  nights: BarDatum[];
  insight: { title: string; text: string };
  relaxations: Relaxation[];
}

/**
 * Donnees « Sommeil et humeur ». SIMULEES pour la demonstration.
 * Responsable MS4 : remplacer par des appels HttpClient vers le microservice Sleep & Mental Wellness
 * (l'humeur et le stress choisis sur la page devront etre envoyes au serveur).
 */
@Injectable({ providedIn: 'root' })
export class SleepWellnessDataService {
  load(): Observable<SleepWellness> {
    return of({
      moods: [
        { value: 'VERY_GOOD', label: 'Très bien', icon: 'face-laugh' },
        { value: 'GOOD', label: 'Bien', icon: 'face-smile' },
        { value: 'AVERAGE', label: 'Moyen', icon: 'face-neutral' },
        { value: 'NOT_GOOD', label: 'Pas très bien', icon: 'face-sad' },
        { value: 'BAD', label: 'Mal', icon: 'face-bad' },
      ],
      stressLevels: [
        { value: 'CALM', label: 'Calme' },
        { value: 'TENSE', label: 'Un peu tendue' },
        { value: 'STRESSED', label: 'Stressée' },
      ],
      lastNight: {
        duration: '7 h 10',
        caption: 'Réveillée une fois',
        bedtime: '23 h 20 à 6 h 30',
        bedtimeCaption: "Comme d'habitude",
        quality: 'Bonne',
        qualityCaption: 'Notée par vous ce matin',
      },
      nights: [
        { label: 'Mer.', value: 410, display: '6 h 50' },
        { label: 'Jeu.', value: 430, display: '7 h 10' },
        { label: 'Ven.', value: 390, display: '6 h 30' },
        { label: 'Sam.', value: 450, display: '7 h 30' },
        { label: 'Dim.', value: 420, display: '7 h' },
        { label: 'Lun.', value: 415, display: '6 h 55' },
        { label: 'Cette nuit', value: 430, display: '7 h 10' },
      ],
      insight: {
        title: 'Un sommeil régulier depuis 2 semaines',
        text: 'Vous dormez environ 7 heures par nuit et vous couchez à la même heure. Votre humeur déclarée est stable.',
      },
      relaxations: [
        { title: 'Respiration calme', details: '5 minutes, guidée à voix haute', action: 'Commencer', primary: true },
        { title: 'Musique douce', details: '20 minutes, avant de dormir', action: 'Écouter', primary: false },
        { title: 'Étirements du soir', details: '10 minutes, assise sur le lit', action: 'Voir les étapes', primary: false },
      ],
    });
  }
}
