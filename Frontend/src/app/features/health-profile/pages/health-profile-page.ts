import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { Observable } from 'rxjs';
import { CurrentUserService } from '../../../core/services/current-user.service';
import { DateBadge, Icon, Notice, PageHeader, StatCard, StatusChip } from '../../../shared/ui';
import {
  AccessEntry,
  HealthProfile,
  HealthProfileDataService,
  MEASURE_LABELS,
  MeasurementType,
} from '../data-access/health-profile.data';

/** Maquettes 02 et 03 : « Ma sante » (mesures, tension sur 7 jours, rendez-vous, dossier), servie par MS3. */
@Component({
  selector: 'wn-health-profile-page',
  imports: [PageHeader, StatCard, StatusChip, Notice, DateBadge, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './health-profile-page.html',
  styleUrl: './health-profile-page.scss',
})
export class HealthProfilePage {
  private readonly data = inject(HealthProfileDataService);
  protected readonly followsSenior = inject(CurrentUserService).viewsFollowedSenior();

  protected readonly profile = signal<HealthProfile | null>(null);
  protected readonly accessLog = signal<AccessEntry[]>([]);
  protected readonly message = signal<string | null>(null);
  protected readonly formError = signal<string | null>(null);
  protected readonly openForm = signal<'measure' | 'appointment' | null>(null);
  protected readonly busy = signal(false);

  protected readonly types = Object.keys(MEASURE_LABELS) as MeasurementType[];
  protected readonly labels = MEASURE_LABELS;

  constructor() {
    this.reload();
  }

  protected toggle(form: 'measure' | 'appointment'): void {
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

  private run(action: Observable<unknown>, ok: string, form: HTMLFormElement): void {
    this.formError.set(null);
    this.busy.set(true);
    action.subscribe({
      next: () => {
        form.reset();
        this.openForm.set(null);
        this.done(ok);
      },
      error: (e) => this.fail(e),
    });
  }

  private done(ok: string): void {
    this.busy.set(false);
    this.message.set(ok);
    this.reload();
  }

  private reload(): void {
    this.data.load().subscribe({ next: (p) => this.profile.set(p), error: (e) => this.fail(e) });
    this.data.accessLog().subscribe((log) => this.accessLog.set(log));
  }

  private field(form: HTMLFormElement, name: string): HTMLInputElement {
    return form.elements.namedItem(name) as HTMLInputElement;
  }

  private fail(e: HttpErrorResponse): void {
    this.busy.set(false);
    this.message.set(
      e.status === 403
        ? "Vous n'avez pas accès à ce dossier de santé."
        : 'Le service Ma santé ne répond pas. Réessayez plus tard.',
    );
  }
}
