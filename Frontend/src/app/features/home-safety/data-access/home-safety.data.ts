import { Injectable } from '@angular/core';
import { Observable, of } from 'rxjs';
import { IconName, Tone } from '../../../shared/ui';

export interface Room {
  name: string;
  icon: IconName;
  tone: Tone;
  temperature: string;
  humidity: string;
  status: 'ok' | 'warn';
  statusLabel: string;
}

export interface Equipment {
  name: string;
  state: string;
  details: string;
}

export interface HomeEvent {
  date: string;
  description: string;
  outcome: string;
}

export interface HomeSafety {
  rooms: Room[];
  alert: { title: string; text: string; action: string } | null;
  equipments: Equipment[];
  history: HomeEvent[];
}

/**
 * Donnees « Ma maison ». SIMULEES pour la demonstration (maquette d'origine : Smart Home).
 * Le sujet de MS6 est en cours de validation : ce dossier pourra etre entierement remplace
 * sans impact sur le reste de l'application.
 */
@Injectable({ providedIn: 'root' })
export class HomeSafetyDataService {
  load(): Observable<HomeSafety> {
    return of({
      rooms: [
        { name: 'Salon', icon: 'home', tone: 'home', temperature: '21 °C', humidity: 'Humidité 45 %', status: 'ok', statusLabel: 'Confortable' },
        { name: 'Chambre', icon: 'moon', tone: 'sleep', temperature: '19 °C', humidity: 'Humidité 50 %', status: 'ok', statusLabel: 'Confortable' },
        { name: 'Salle de bain', icon: 'droplet', tone: 'water', temperature: '23 °C', humidity: 'Humidité 72 %', status: 'warn', statusLabel: 'Un peu humide' },
      ],
      alert: {
        title: 'La salle de bain reste humide depuis 3 jours',
        text: 'Pensez à ouvrir la fenêtre 10 minutes après la douche.',
        action: "C'est fait, j'ai aéré",
      },
      equipments: [
        { name: 'Détecteur de fumée', state: 'Fonctionne', details: 'Pile 80 %' },
        { name: "Porte d'entrée", state: 'Fermée', details: 'Depuis 18 h' },
        { name: 'Thermostat', state: 'Réglé sur 21 °C', details: 'Automatique' },
        { name: 'Veilleuse du couloir', state: 'Allumée la nuit', details: 'De 22 h à 7 h' },
      ],
      history: [
        { date: '8 novembre', description: 'Fenêtre de la cuisine restée ouverte 2 heures', outcome: 'Réglé' },
        { date: '1er novembre', description: 'Pile faible du détecteur de fumée', outcome: 'Pile changée' },
      ],
    });
  }
}
