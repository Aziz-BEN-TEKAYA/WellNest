import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { Observable } from 'rxjs';
import { CurrentUserService } from '../../../core/services/current-user.service';
import { DateBadge, Icon, Notice, PageHeader, StatCard, StatusChip, ViewerTextPipe } from '../../../shared/ui';
import { EmergencyPassCard } from './emergency-pass-card/emergency-pass-card';
import { HealthWeatherCard } from './health-weather-card/health-weather-card';
import { normalizeText, recognizeAllergen } from '../../../shared/utils/allergens';
import { describeCondition, recognizeConditions } from '../../../shared/utils/conditions';
import {
  AccessEntry,
  HealthInsights,
  HealthProfile,
  HealthProfileDataService,
  MEASURE_LABELS,
  MeasurementType,
} from '../data-access/health-profile.data';

type FormName = 'measure' | 'appointment' | 'allergy' | 'treatment' | 'history';

/** Maquettes 02 et 03 : « Ma sante » (mesures, tension sur 7 jours, rendez-vous, dossier), servie par MS3. */
@Component({
  selector: 'wn-health-profile-page',
  imports: [PageHeader, StatCard, StatusChip, Notice, DateBadge, Icon, HealthWeatherCard, EmergencyPassCard, ViewerTextPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './health-profile-page.html',
  styleUrl: './health-profile-page.scss',
})
export class HealthProfilePage {
  private readonly data = inject(HealthProfileDataService);
  protected readonly followsSenior = inject(CurrentUserService).viewsFollowedSenior();

  protected readonly profile = signal<HealthProfile | null>(null);
  protected readonly accessLog = signal<AccessEntry[]>([]);
  /** Tendances sur 30 jours et alertes enregistrees par Health Profile. */
  protected readonly insights = signal<HealthInsights | null>(null);
  protected readonly message = signal<string | null>(null);
  protected readonly formError = signal<string | null>(null);
  protected readonly openForm = signal<FormName | null>(null);
  protected readonly busy = signal(false);

  protected readonly types = Object.keys(MEASURE_LABELS) as MeasurementType[];
  protected readonly labels = MEASURE_LABELS;

  constructor() {
    this.reload();
  }

  protected toggle(form: FormName): void {
    this.formError.set(null);
    this.openForm.set(this.openForm() === form ? null : form);
  }

  protected saveMeasure(form: HTMLFormElement): void {
    const type = this.field(form, 'type').value as MeasurementType;
    const value = Number(this.field(form, 'value').value.replace(',', '.'));
    if (!(value > 0)) {
      this.formError.set('Indiquez la valeur mesurée, par exemple 12,5 pour la tension.');
      return;
    }
    const p = this.profile();
    if (!p) return;
    this.run(this.data.addMeasurement(p.profileId, type, value), 'Mesure enregistrée.', form);
  }

  protected saveAppointment(form: HTMLFormElement): void {
    const date = this.field(form, 'date').value;
    const time = this.field(form, 'time').value || '09:00';
    const doctor = this.field(form, 'doctor').value.trim();
    if (!date || !doctor) {
      this.formError.set(!date ? 'Choisissez la date du rendez-vous.' : 'Indiquez avec qui est le rendez-vous.');
      return;
    }
    const p = this.profile();
    if (!p) return;
    const reason = this.field(form, 'reason').value.trim();
    this.run(this.data.addAppointment(p.profileId, `${date}T${time}:00`, doctor, reason), 'Rendez-vous ajouté.', form);
  }

  protected removeAppointment(id: number): void {
    this.busy.set(true);
    this.data.deleteAppointment(id).subscribe({
      next: () => this.done('Rendez-vous supprimé.'),
      error: (e) => this.fail(e),
    });
  }

  // ---------- Mon dossier : allergies, traitements, antecedents ----------

  /** Texte tape dans « Allergie », pour expliquer ce qui sera surveille dans les repas. */
  protected readonly allergyText = signal('');
  protected readonly allergyHint = computed(() => {
    const text = this.allergyText().trim();
    if (text.length < 3) return null;
    const rule = recognizeAllergen(text);
    if (!rule) {
      return { known: false, suggest: null, text: `Nous signalerons dans vos repas les plats dont le nom contient « ${text} ».` };
    }
    if (!rule.foods.length) {
      return { known: true, suggest: null, text: 'Allergie à un médicament : elle est notée dans votre dossier, elle ne concerne pas les repas.' };
    }
    const suggest = normalizeText(text) === normalizeText(rule.name) ? null : rule.name;
    return { known: true, suggest, text: `Reconnu : ${rule.kind}. Dans vos repas, nous signalerons par exemple : ${rule.examples.join(', ')}.` };
  });

  protected useAllergyName(input: HTMLInputElement, name: string): void {
    input.value = name;
    this.allergyText.set(name);
    input.focus();
  }

  protected saveAllergy(form: HTMLFormElement): void {
    const name = this.field(form, 'name').value.trim();
    if (!name) {
      this.formError.set("Indiquez l'allergie, par exemple « Arachide » ou « Pénicilline ».");
      return;
    }
    const p = this.profile();
    if (!p) return;
    // Meme allergie ecrite autrement (« Lactose » deja la, « intolérance au lactose » saisie).
    const rule = recognizeAllergen(name);
    const same = p.record.allergies.find(
      (a) => normalizeText(a.label) === normalizeText(name) || (rule?.foods.length && recognizeAllergen(a.label)?.id === rule.id),
    );
    if (same) {
      this.formError.set(`Cette allergie est déjà dans votre dossier (« ${same.label} »).`);
      return;
    }
    this.allergyText.set('');
    this.run(this.data.addAllergy(p.profileId, name), 'Allergie ajoutée.', form);
  }

  protected saveTreatment(form: HTMLFormElement): void {
    const name = this.field(form, 'name').value.trim();
    const start = this.field(form, 'start').value || null;
    const end = this.field(form, 'end').value || null;
    if (!name) {
      this.formError.set('Indiquez le nom du médicament ou du traitement.');
      return;
    }
    if (start && end && end < start) {
      this.formError.set('La date de fin doit être après la date de début.');
      return;
    }
    const p = this.profile();
    if (!p) return;
    this.run(this.data.addTreatment(p.profileId, name, this.field(form, 'dosage').value.trim(), start, end), 'Traitement ajouté.', form);
  }

  /** Texte tape dans « Antécédent », pour expliquer ce qui en sera tire pour les repas et l'activite. */
  protected readonly historyText = signal('');
  protected readonly historyHint = computed(() => {
    const text = this.historyText().trim();
    if (text.length < 3) return null;
    const rules = recognizeConditions(text);
    if (!rules.length) return { suggest: null, lines: ['Noté dans votre dossier. Il ne change pas les conseils de repas ni d’activité.'] };
    // Un seul mot mal ecrit (« diabéte », « tention ») : proposer le nom correct.
    const single = rules.length === 1 && !text.includes(' ') && text.toLowerCase() !== rules[0].name.toLowerCase();
    return { suggest: single ? rules[0].name : null, lines: rules.map(describeCondition) };
  });

  protected useHistoryName(input: HTMLInputElement, name: string): void {
    input.value = name;
    this.historyText.set(name);
    input.focus();
  }

  protected saveHistory(form: HTMLFormElement): void {
    const text = this.field(form, 'text').value.trim().replace(/\s*\n\s*/g, ' ');
    if (!text) {
      this.formError.set('Décrivez l\'antécédent, par exemple « Diabète type 2 » ou « Opération du genou en 2019 ».');
      return;
    }
    const p = this.profile();
    if (!p) return;
    const same = p.record.history.find((h) => normalizeText(h) === normalizeText(text));
    if (same) {
      this.formError.set(`Cet antécédent est déjà dans votre dossier (« ${same} »).`);
      return;
    }
    this.historyText.set('');
    this.run(this.data.saveHistory(p, [...p.record.history, text]), 'Antécédent ajouté.', form);
  }

  // ---------- Modifier en place (allergie, traitement, rendez-vous) et supprimer une mesure ----------

  /** Element en cours de modification, par exemple « allergy-3 » ; un seul a la fois. */
  protected readonly editing = signal<string | null>(null);

  protected edit(key: string | null): void {
    this.formError.set(null);
    this.openForm.set(null);
    this.editing.set(this.editing() === key ? null : key);
  }

  protected updateAllergy(id: number, form: HTMLFormElement): void {
    const name = this.field(form, 'name').value.trim();
    if (!name) {
      this.formError.set("Indiquez l'allergie.");
      return;
    }
    this.runEdit(this.data.updateAllergy(id, name), 'Allergie modifiée.');
  }

  protected updateTreatment(id: number, form: HTMLFormElement): void {
    const name = this.field(form, 'name').value.trim();
    const start = this.field(form, 'start').value || null;
    const end = this.field(form, 'end').value || null;
    if (!name) {
      this.formError.set('Indiquez le nom du médicament ou du traitement.');
      return;
    }
    if (start && end && end < start) {
      this.formError.set('La date de fin doit être après la date de début.');
      return;
    }
    this.runEdit(this.data.updateTreatment(id, name, this.field(form, 'dosage').value.trim(), start, end), 'Traitement modifié.');
  }

  protected updateAppointment(id: number, form: HTMLFormElement): void {
    const date = this.field(form, 'date').value;
    const time = this.field(form, 'time').value || '09:00';
    const doctor = this.field(form, 'doctor').value.trim();
    if (!date || !doctor) {
      this.formError.set(!date ? 'Choisissez la date du rendez-vous.' : 'Indiquez avec qui est le rendez-vous.');
      return;
    }
    this.runEdit(
      this.data.updateAppointment(id, `${date}T${time}:00`, doctor, this.field(form, 'reason').value.trim()),
      'Rendez-vous modifié.',
    );
  }

  protected removeMeasure(id: number, label: string): void {
    if (!confirm(`Supprimer la mesure « ${label} » ? Elle sera retirée de votre suivi.`)) return;
    this.remove(this.data.deleteMeasurement(id), 'Mesure supprimée.');
  }

  private runEdit(action: Observable<unknown>, ok: string): void {
    this.formError.set(null);
    this.busy.set(true);
    action.subscribe({
      next: () => {
        this.editing.set(null);
        this.done(ok);
      },
      error: (e) => {
        this.fail(e);
        this.formError.set(this.message());
      },
    });
  }

  protected removeAllergy(id: number, label: string): void {
    if (!confirm(`Retirer l'allergie « ${label} » de votre dossier ?`)) return;
    this.remove(this.data.deleteAllergy(id), 'Allergie retirée.');
  }

  protected removeTreatment(id: number, label: string): void {
    if (!confirm(`Retirer le traitement « ${label} » de votre dossier ?`)) return;
    this.remove(this.data.deleteTreatment(id), 'Traitement retiré.');
  }

  protected removeHistory(index: number): void {
    const p = this.profile();
    if (!p || !confirm(`Retirer l'antécédent « ${p.record.history[index]} » ?`)) return;
    this.remove(this.data.saveHistory(p, p.record.history.filter((_, i) => i !== index)), 'Antécédent retiré.');
  }

  private remove(action: Observable<unknown>, ok: string): void {
    this.busy.set(true);
    action.subscribe({ next: () => this.done(ok), error: (e) => this.fail(e) });
  }

  private run(action: Observable<unknown>, ok: string, form: HTMLFormElement): void {
    this.formError.set(null);
    this.busy.set(true);
    action.subscribe({
      next: () => {
        form.reset();
        this.openForm.set(null);
        this.done(ok);
      },
      error: (e) => {
        this.fail(e);
        this.formError.set(this.message());
      },
    });
  }

  private done(ok: string): void {
    this.busy.set(false);
    this.message.set(ok);
    this.reload();
  }

  private reload(): void {
    this.data.load().subscribe({
      next: (p) => {
        this.profile.set(p);
        this.data.insights(p.profileId).subscribe((i) => this.insights.set(i));
      },
      error: (e) => this.fail(e),
    });
    this.data.accessLog().subscribe((log) => this.accessLog.set(log));
  }

  private field(form: HTMLFormElement, name: string): HTMLInputElement {
    return form.elements.namedItem(name) as HTMLInputElement;
  }

  private fail(e: HttpErrorResponse): void {
    this.busy.set(false);
    const serverMessage = (e.error as { message?: string } | null)?.message;
    this.message.set(
      e.status === 403
        ? (serverMessage ?? "Vous n'avez pas accès à ce dossier de santé.")
        : e.status === 400
          ? 'Certaines informations ne sont pas valides. Vérifiez le formulaire.'
          : 'Le service Ma santé ne répond pas. Réessayez plus tard.',
    );
  }
}
