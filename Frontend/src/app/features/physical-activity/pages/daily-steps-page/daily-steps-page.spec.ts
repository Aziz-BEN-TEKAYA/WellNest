import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { APP_CONFIG, DEFAULT_APP_CONFIG } from '../../../../core/config/app-config';
import { CurrentUserService } from '../../../../core/services/current-user.service';
import { toIsoDate } from '../../../../shared/utils/dates';
import { DailyStepsPage } from './daily-steps-page';

const DAILY = '/api/v1/activity/daily';
const TODAY = toIsoDate(new Date());
const SAVED = {
  id: 7, userId: 'u1', date: TODAY, steps: 3240, distanceMeters: 2100, activeMinutes: 35, sedentaryMinutes: 0, source: 'MANUAL',
};

describe('DailyStepsPage', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<DailyStepsPage>;
  let navigate: ReturnType<typeof vi.spyOn>;

  const page = () => fixture.nativeElement as HTMLElement;
  const field = (id: string) => page().querySelector<HTMLInputElement>(`#${id}`)!;
  const type = (id: string, value: string) => {
    field(id).value = value;
    field(id).dispatchEvent(new Event('input'));
  };
  const answerDay = async (list: unknown[]) => {
    http.expectOne((r) => r.method === 'GET' && r.url === DAILY).flush(list);
    await fixture.whenStable();
  };
  const submit = async () => {
    page().querySelector('form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
  };

  beforeEach(async () => {
    TestBed.configureTestingModule({
      imports: [DailyStepsPage],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: APP_CONFIG, useValue: DEFAULT_APP_CONFIG },
        { provide: CurrentUserService, useValue: { userId: () => 'u1', firstName: () => 'Fatima' } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    fixture = TestBed.createComponent(DailyStepsPage);
    await fixture.whenStable();
  });

  afterEach(() => http.verify());

  it('cree la journee quand rien n\'est enregistre', async () => {
    await answerDay([]);
    type('steps', '4200');
    type('distance', '2.5');
    await submit();

    const request = http.expectOne({ method: 'POST', url: DAILY });
    expect(request.request.body).toEqual({
      userId: 'u1', date: TODAY, steps: 4200, activeMinutes: null, sedentaryMinutes: null, distanceMeters: 2500, source: 'MANUAL',
    });
    request.flush({ ...SAVED, steps: 4200 });
    expect(navigate).toHaveBeenCalledWith(['/activite'], { queryParams: { pas: TODAY } });
  });

  it('pre-remplit puis corrige une journee existante', async () => {
    await answerDay([SAVED]);
    expect(field('steps').value).toBe('3240');
    expect(field('sedentary').value).toBe(''); // 0 = champ laisse vide
    type('steps', '5000');
    await submit();
    const request = http.expectOne({ method: 'PUT', url: `${DAILY}/7` });
    expect(request.request.body.steps).toBe(5000);
    request.flush({ ...SAVED, steps: 5000 });
  });

  it('vide les champs en passant a un jour sans donnees', async () => {
    await answerDay([SAVED]);
    type('date', '2026-01-05');
    await answerDay([]);
    expect(field('steps').value).toBe('');
  });

  it('refuse un formulaire sans pas ou de plus de 24 heures', async () => {
    await answerDay([]);
    await submit();
    expect(page().textContent).toContain('Indiquez un nombre de pas');
    type('steps', '4200');
    type('active', '800');
    type('sedentary', '900');
    await submit();
    expect(page().textContent).toContain('dépassent 24 heures');
    http.expectNone({ method: 'POST', url: DAILY });
  });
});
