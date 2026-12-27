import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { Observable } from 'rxjs';
import { CurrentUserService } from '../../../core/services/current-user.service';
import { BarChart, BarDatum, Icon, IconName, Notice, PageHeader, StatCard } from '../../../shared/ui';
import {
  MoodLevel,
  REMINDER_KINDS,
  RelaxationType,
  ReminderType,
  SleepRecord,
  SleepWellness,
  SleepWellnessDataService,
  WellnessReminder,
  addDays,
  clockValue,
  dueReminders,
  formatClock,
  formatDuration,
  formatReminderTime,
  isoDate,
  nightTimes,
} from '../data-access/sleep-wellness.data';

interface Relaxation {
  type: RelaxationType;
  title: string;
  minutes: number;
  steps: string;
}

const DAY_LABELS = ['Dim.', 'Lun.', 'Mar.', 'Mer.', 'Jeu.', 'Ven.', 'Sam.'];

/** Maquettes 08 et 09 : « Sommeil et humeur », branchee sur MS4. */
@Component({
  selector: 'wn-sleep-wellness-page',
  imports: [PageHeader, StatCard, BarChart, Notice, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './sleep-wellness-page.html',
  styleUrl: './sleep-wellness-page.scss',
})
export class SleepWellnessPage {
  private readonly data = inject(SleepWellnessDataService);
  /** Un aidant consulte les donnees du senior : il ne note pas l'humeur a sa place. */
  protected readonly viewer = inject(CurrentUserService).viewsFollowedSenior();

  protected readonly day = signal<SleepWellness | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly message = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected readonly moods: { value: MoodLevel; label: string; icon: IconName }[] = [
    { value: 'VERY_GOOD', label: 'Très bien', icon: 'face-laugh' },
    { value: 'GOOD', label: 'Bien', icon: 'face-smile' },
    { value: 'NEUTRAL', label: 'Moyen', icon: 'face-neutral' },
    { value: 'NOT_GREAT', label: 'Pas très bien', icon: 'face-sad' },
    { value: 'BAD', label: 'Mal', icon: 'face-bad' },
  ];
  /** Trois choix simples, enregistres sur l'echelle 1 a 5 de MS4. */
  protected readonly stressLevels = [
    { value: 1, label: 'Calme' },
    { value: 3, label: 'Un peu tendu(e)' },
    { value: 5, label: 'Stressé(e)' },
  ];
  protected readonly qualities = [
    { value: 1, label: 'Très mauvaise' },
    { value: 2, label: 'Mauvaise' },
    { value: 3, label: 'Moyenne' },
    { value: 4, label: 'Bonne' },
    { value: 5, label: 'Très bonne' },
  ];
  protected readonly wakings = [
    { value: 0, label: 'Aucun' },
    { value: 1, label: '1 fois' },
    { value: 2, label: '2 fois' },
    { value: 3, label: '3 fois ou plus' },
  ];
  protected readonly relaxations: Relaxation[] = [
    { type: 'BREATHING', title: 'Respiration calme', minutes: 5, steps: 'Inspirez par le nez en comptant jusqu’à 4, soufflez doucement jusqu’à 6. Recommencez 10 fois.' },
    { type: 'MUSIC', title: 'Musique douce', minutes: 20, steps: 'Une musique calme, assis(e) confortablement, avant de dormir.' },
    { type: 'STRETCHING', title: 'Étirements du soir', minutes: 10, steps: 'Assis(e) sur le lit : roulez les épaules, tournez la tête lentement, étirez les bras.' },
  ];

  protected readonly moodLabel = computed(() => this.moods.find((m) => m.value === this.day()?.mood?.moodLevel)?.label ?? null);
  protected readonly stressChoice = computed(() => {
    const level = this.day()?.stress?.stressLevel;
    if (level === undefined) return null;
    // Une saisie faite ailleurs (ex. 2 ou 4) s'affiche sur le choix le plus proche.
    return this.stressLevels.reduce((best, s) => (Math.abs(s.value - level) < Math.abs(best.value - level) ? s : best));
  });

  /** La nuit la plus recente, et la nuit qui finit aujourd'hui (pour la modifier au lieu d'en creer une). */
  protected readonly lastNight = computed(() => this.day()?.nights[0] ?? null);
  protected readonly todayNight = computed(() => this.day()?.nights.find((n) => n.sleepDate === isoDate(new Date())) ?? null);

  protected readonly lastNightTitle = computed(() => {
    const n = this.lastNight();
    if (!n) return 'Cette nuit';
    if (n.sleepDate === isoDate(new Date())) return 'Cette nuit';
    if (n.sleepDate === isoDate(addDays(new Date(), -1))) return 'La nuit d’hier';
    return `Nuit du ${new Date(n.sleepDate + 'T12:00').toLocaleDateString('fr-FR', { day: 'numeric', month: 'long' })}`;
  });
  protected readonly lastNightStats = computed(() => {
    const n = this.lastNight();
    if (!n) return null;
    const w = n.nightWakings ?? 0;
    return {
      duration: formatDuration(n.durationMinutes),
      wakings: w === 0 ? 'Sans vous réveiller' : w === 1 ? 'Réveillé(e) une fois' : `Réveillé(e) ${w} fois`,
      hours: `${formatClock(n.bedtime)} à ${formatClock(n.wakeupTime)}`,
      quality: this.qualities.find((q) => q.value === n.sleepQuality)?.label ?? '—',
    };
  });

  /** 7 dernieres nuits, du plus ancien a aujourd'hui ; une nuit non notee vaut 0 et s'affiche « — ». */
  protected readonly chart = computed<BarDatum[]>(() => {
    const byDate = new Map((this.day()?.nights ?? []).map((n) => [n.sleepDate, n]));
    return Array.from({ length: 7 }, (_, i) => {
      const date = addDays(new Date(), i - 6);
      const night = byDate.get(isoDate(date));
      return {
        label: i === 6 ? 'Cette nuit' : DAY_LABELS[date.getDay()],
        value: night?.durationMinutes ?? 0,
        display: night ? formatDuration(night.durationMinutes) : '—',
      };
    });
  });

  /** Constat calcule sur les nuits notees (pas un avis medical). */
  protected readonly insight = computed(() => {
    const nights = this.day()?.nights ?? [];
    if (nights.length < 3) {
      return { ok: false, title: 'Notez vos nuits quelques jours', text: 'À partir de 3 nuits notées, vous verrez ici vos habitudes de sommeil.' };
    }
    const avg = nights.reduce((s, n) => s + n.durationMinutes, 0) / nights.length;
    // Heure du coucher en minutes autour de minuit (23 h 30 -> -30, 0 h 15 -> 15) pour mesurer la regularite.
    const beds = nights.map((n) => {
      const [h, m] = clockValue(n.bedtime).split(':').map(Number);
      return ((h * 60 + m + 720) % 1440) - 720;
    });
    const regular = Math.max(...beds) - Math.min(...beds) <= 60;
    const text =
      `Sur vos ${nights.length} dernières nuits notées, vous dormez en moyenne ${formatDuration(avg)}` +
      (regular ? ' et vous vous couchez à peu près à la même heure.' : '. L’heure du coucher varie d’un soir à l’autre.');
    const ok = avg >= 360 && regular;
    return { ok, title: ok ? 'Un sommeil régulier' : 'Vos habitudes de sommeil', text };
  });

  protected readonly doneThisWeek = computed(() => {
    const counts = new Map<RelaxationType, number>();
    for (const r of this.day()?.relaxations ?? []) counts.set(r.activityType, (counts.get(r.activityType) ?? 0) + 1);
    return counts;
  });

  // ---------- Rappels (MS4 les enregistre ; la page les affiche a l'heure) ----------
  protected readonly reminderKinds = REMINDER_KINDS;
  protected readonly reminderTypes = Object.keys(REMINDER_KINDS) as ReminderType[];
  protected readonly formatReminderTime = formatReminderTime;
  /** Heure du dernier chargement : sert a savoir quels rappels sont arrives. */
  private readonly loadedAt = signal(new Date());
  protected readonly due = computed(() => {
    const d = this.day();
    return d && !this.viewer ? dueReminders(d, this.loadedAt()) : [];
  });
  protected readonly showReminderForm = signal(false);
  protected readonly reminderType = signal<ReminderType>('SLEEP_LOG');
  protected readonly reminderTime = signal(REMINDER_KINDS.SLEEP_LOG.defaultTime);
  protected readonly reminderError = signal<string | null>(null);

  protected chooseReminderType(type: ReminderType): void {
    this.reminderType.set(type);
    this.reminderTime.set(REMINDER_KINDS[type].defaultTime);
  }

  protected addReminder(): void {
    if (!this.reminderTime()) {
      this.reminderError.set('Choisissez l’heure du rappel.');
      return;
    }
    this.reminderError.set(null);
    const kind = REMINDER_KINDS[this.reminderType()];
    this.run(
      this.data.addReminder(this.reminderType(), this.reminderTime()),
      `Rappel « ${kind.label} » ajouté pour ${formatReminderTime(this.reminderTime() + ':00')}.`,
      () => this.showReminderForm.set(false),
      (msg) => this.reminderError.set(msg),
    );
  }

  protected toggleReminder(r: WellnessReminder): void {
    const label = REMINDER_KINDS[r.reminderType].label;
    this.run(this.data.updateReminder(r, { enabled: !r.enabled }), r.enabled ? `Rappel « ${label} » en pause.` : `Rappel « ${label} » réactivé.`);
  }

  protected deleteReminder(r: WellnessReminder): void {
    this.run(this.data.deleteReminder(r.id), `Rappel « ${REMINDER_KINDS[r.reminderType].label} » supprimé.`);
  }

  // ---------- Formulaire « Ma nuit » ----------
  protected readonly showNightForm = signal(false);
  protected readonly bed = signal('22:30');
  protected readonly wake = signal('07:00');
  protected readonly quality = signal<number | null>(null);
  protected readonly waking = signal(0);
  protected readonly nightError = signal<string | null>(null);

  constructor() {
    this.reload();
  }

  protected chooseMood(value: MoodLevel): void {
    const d = this.day();
    if (!d || d.mood?.moodLevel === value) return;
    this.run(this.data.saveMood(value, d.mood), 'Humeur enregistrée. Merci !');
  }

  protected chooseStress(value: number): void {
    const d = this.day();
    if (!d || d.stress?.stressLevel === value) return;
    this.run(this.data.saveStress(value, d.stress), 'Niveau de stress enregistré.');
  }

  protected openNightForm(): void {
    const n = this.todayNight();
    this.bed.set(n ? clockValue(n.bedtime) : '22:30');
    this.wake.set(n ? clockValue(n.wakeupTime) : '07:00');
    this.quality.set(n?.sleepQuality ?? null);
    this.waking.set(Math.min(n?.nightWakings ?? 0, 3));
    this.nightError.set(null);
    this.showNightForm.set(true);
  }

  protected saveNight(): void {
    if (!this.bed() || !this.wake()) {
      this.nightError.set('Indiquez l’heure du coucher et celle du réveil.');
      return;
    }
    if (this.quality() === null) {
      this.nightError.set('Dites-nous comment vous avez dormi.');
      return;
    }
    const night = { ...nightTimes(this.bed(), this.wake(), new Date()), sleepQuality: this.quality()!, nightWakings: this.waking() };
    this.nightError.set(null);
    this.run(
      this.data.saveNight(night, this.todayNight() ?? undefined),
      this.todayNight() ? 'Nuit modifiée.' : 'Nuit enregistrée.',
      () => this.showNightForm.set(false),
      (msg) => this.nightError.set(msg),
    );
  }

  // ---------- Effacer une saisie faite par erreur (DELETE de MS4) ----------
  protected clearMood(): void {
    const m = this.day()?.mood;
    if (m && confirm('Effacer l’humeur notée aujourd’hui ?')) this.run(this.data.deleteEntry('mood-entries', m.id), 'Humeur effacée.');
  }

  protected clearStress(): void {
    const s = this.day()?.stress;
    if (s && confirm('Effacer le niveau de stress noté aujourd’hui ?')) this.run(this.data.deleteEntry('stress-entries', s.id), 'Stress effacé.');
  }

  protected deleteNight(): void {
    const n = this.lastNight();
    if (n && confirm('Supprimer cette nuit de votre suivi ?')) {
      this.run(this.data.deleteEntry('sleep-records', n.id), 'Nuit supprimée.', () => this.showNightForm.set(false));
    }
  }

  /** Retire la derniere detente de ce type notee cette semaine (un « Je l’ai fait » touche par erreur). */
  protected undoRelaxation(r: Relaxation): void {
    const last = [...(this.day()?.relaxations ?? [])]
      .filter((x) => x.activityType === r.type)
      .sort((a, b) => b.activityDate.localeCompare(a.activityDate) || b.id - a.id)[0];
    if (last && confirm(`Retirer la dernière « ${r.title} » notée ?`)) {
      this.run(this.data.deleteEntry('wellness-activities', last.id), `« ${r.title} » retirée.`);
    }
  }

  protected relaxed(r: Relaxation): void {
    this.run(this.data.addRelaxation(r.type, r.minutes), `« ${r.title} » noté. Bravo !`);
  }

  private run(action: Observable<unknown>, ok: string, after?: () => void, onError?: (msg: string) => void): void {
    this.busy.set(true);
    action.subscribe({
      next: () => {
        this.busy.set(false);
        this.message.set(ok);
        after?.();
        this.reload();
      },
      error: (e: HttpErrorResponse) => {
        this.busy.set(false);
        const msg = this.explain(e);
        if (onError) onError(msg);
        else this.message.set(msg);
      },
    });
  }

  private reload(): void {
    this.data.load().subscribe({
      next: (d) => {
        this.loadedAt.set(new Date());
        this.day.set(d);
        this.error.set(null);
      },
      error: () => this.error.set('Le service Sommeil et humeur ne répond pas. Réessayez plus tard.'),
    });
  }

  protected retry(): void {
    this.reload();
  }

  private explain(e: HttpErrorResponse): string {
    if (e.status === 409) return e.error?.detail ?? e.error?.message ?? 'Ce rappel existe déjà à cette heure.';
    if (e.status === 403) return e.error?.detail ?? e.error?.message ?? 'Vous ne pouvez pas modifier ces informations.';
    const fields = e.error?.errors as Record<string, string> | undefined;
    return (fields && Object.values(fields)[0]) || e.error?.detail || 'Le service Sommeil et humeur ne répond pas. Réessayez plus tard.';
  }
}
