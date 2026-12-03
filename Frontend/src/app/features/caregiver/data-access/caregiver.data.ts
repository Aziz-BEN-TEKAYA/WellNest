import { Injectable } from '@angular/core';
import { Observable, of } from 'rxjs';

export interface Contact {
  name: string;
  relation: string;
  phone: string;
  /** Couleur de l'avatar : 'blue' | 'sand' | 'lavender' */
  color: 'blue' | 'sand' | 'lavender';
}

export interface Invitation {
  title: string;
  details: string;
}

export interface Visit {
  day: number;
  month: string;
  title: string;
  details: string;
}

export interface Permission {
  person: string;
  dailyReport: boolean;
  activity: boolean;
  health: boolean;
}

export interface CaregiverData {
  contacts: Contact[];
  invitation: Invitation | null;
  visits: Visit[];
  permissions: Permission[];
}

/**
 * Donnees « Mes proches ». SIMULEES pour la demonstration.
 * Responsable MS5 : remplacer par des appels HttpClient vers le microservice Caregiver & Social.
 */
@Injectable({ providedIn: 'root' })
export class CaregiverDataService {
  load(): Observable<CaregiverData> {
    return of({
      contacts: [
        { name: 'Sami', relation: 'Votre fils', phone: '+21600000001', color: 'blue' },
        { name: 'Leïla', relation: 'Aide à domicile', phone: '+21600000002', color: 'sand' },
        { name: 'Amel', relation: 'Amie, club de lecture', phone: '+21600000003', color: 'lavender' },
      ],
      invitation: { title: 'Club de lecture', details: 'Mercredi 18 novembre à 16 h, bibliothèque du quartier, 6 participants' },
      visits: [
        { day: 14, month: 'nov.', title: 'Visite de Sami', details: 'Samedi à 15 h, à la maison' },
        { day: 19, month: 'nov.', title: 'Atelier mémoire', details: 'Jeudi à 14 h, club des seniors' },
      ],
      permissions: [
        { person: 'Sami', dailyReport: false, activity: true, health: false },
        { person: 'Leïla', dailyReport: true, activity: true, health: true },
        { person: 'Amel', dailyReport: false, activity: false, health: false },
      ],
    });
  }
}
