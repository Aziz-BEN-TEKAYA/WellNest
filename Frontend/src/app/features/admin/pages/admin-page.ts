import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { Icon, Notice, PageHeader } from '../../../shared/ui';
import { AdminDataService, SeniorAccount } from '../data-access/admin.data';

type State = { status: 'loading' } | { status: 'error'; forbidden: boolean } | { status: 'ready'; seniors: SeniorAccount[] };

/**
 * Administration : la liste des seniors inscrits. « Consulter » ouvre leurs pages en lecture seule
 * (les microservices autorisent la lecture au role ADMIN ; le front bloque toute modification).
 */
@Component({
  selector: 'wn-admin-page',
  imports: [PageHeader, Notice, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './admin-page.html',
  styleUrl: './admin-page.scss',
})
export class AdminPage {
  private readonly data = inject(AdminDataService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly state = signal<State>({ status: 'loading' });
  protected readonly query = signal('');
  protected readonly seniors = computed(() => {
    const s = this.state();
    if (s.status !== 'ready') return [];
    const q = this.query().trim().toLocaleLowerCase('fr');
    return q ? s.seniors.filter((x) => `${x.name} ${x.username} ${x.email ?? ''}`.toLocaleLowerCase('fr').includes(q)) : s.seniors;
  });
  protected readonly total = computed(() => {
    const s = this.state();
    return s.status === 'ready' ? s.seniors.length : 0;
  });

  constructor() {
    this.auth.viewSenior(null);
    this.reload();
  }

  protected reload(): void {
    this.state.set({ status: 'loading' });
    this.data.seniors().subscribe({
      next: (seniors) => this.state.set({ status: 'ready', seniors }),
      error: (e: { status?: number }) => this.state.set({ status: 'error', forbidden: e?.status === 403 }),
    });
  }

  protected consult(senior: SeniorAccount): void {
    this.auth.viewSenior({ id: senior.id, name: senior.name });
    void this.router.navigateByUrl('/accueil');
  }
}
