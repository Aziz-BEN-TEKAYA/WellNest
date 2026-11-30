import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { CurrentUserService } from '../../../core/services/current-user.service';
import { Icon, PageHeader, SimulatedBadge } from '../../../shared/ui';
import { fullDate } from '../../../shared/utils/dates';
import { DailyReportDataService } from '../data-access/daily-report.data';

/** Maquette 14 : « Mon rapport du jour » (genere par l'AI Engine). */
@Component({
  selector: 'wn-daily-report-page',
  imports: [PageHeader, SimulatedBadge, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './daily-report-page.html',
  styleUrl: './daily-report-page.scss',
})
export class DailyReportPage {
  protected readonly report = toSignal(inject(DailyReportDataService).load());
  protected readonly date = capitalize(fullDate(new Date()));
  protected readonly intro = `Bonjour ${inject(CurrentUserService).firstName()}. Voici, en quelques mots, comment se sont passés vos derniers jours par rapport à vos habitudes.`;
}

function capitalize(text: string): string {
  return text.charAt(0).toUpperCase() + text.slice(1);
}
