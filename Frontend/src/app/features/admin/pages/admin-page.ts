import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { Icon, Notice, PageHeader } from '../../../shared/ui';
import { AdminDataService, SeniorAccount } from '../data-access/admin.data';
import { AuditJournal } from '../ui/audit-journal';
import { deName } from '../../../shared/utils/french';

type State = { status: 'loading' } | { status: 'error'; forbidden: boolean } | { status: 'ready'; seniors: SeniorAccount[] };

/**
 * Administration : la liste des seniors inscrits. « Consulter » ouvre leurs pages en lecture seule
 * (les microservices autorisent la lecture au role ADMIN ; le front bloque toute modification).
 */
@Component({
  selector: 'wn-admin-page',
  imports: [PageHeader, Notice, Icon, AuditJournal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './admin-page.html',
  styleUrl: './admin-page.scss',
})
export class AdminPage {
  protected readonly deName = deName;
  private readonly data = inject(AdminDataService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly state = signal<State>({ status: 'loading' });
  protected readonly query = signal('');
  /** Validation d'un aidant ou d'un professionnel : compte en cours, choix de la personne accompagnee, resultat. */
  protected readonly validating = signal<string | null>(null);
  protected readonly followChoice = signal<Record<string, string>>({});
  protected readonly validation = signal<{ ok: boolean; text: string } | null>(null);
  /** Personnes qu'un compte peut accompagner : les retraite(e)s sans demande en cours, sauf lui-meme. */
  protected candidates(account: SeniorAccount): SeniorAccount[] {
    const s = this.state();
    return s.status === 'ready' ? s.seniors.filter((x) => x.id !== account.id && !x.declared) : [];
  }
  /** Personne choisie, ou celle dont l'e-mail a ete donne a l'inscription. */
  protected followedOf(account: SeniorAccount): string {
    const chosen = this.followChoice()[account.id];
    if (chosen !== undefined) return chosen;
    const email = account.declared?.followedEmail;
    return (email && this.candidates(account).find((x) => x.email?.toLowerCase() === email)?.id) || '';
  }
  protected chooseFollowed(account: SeniorAccount, id: string): void {
    this.followChoice.update((c) => ({ ...c, [account.id]: id }));
  }

  protected validate(account: SeniorAccount): void {
    const declared = account.declared;
    const followed = this.candidates(account).find((x) => x.id === this.followedOf(account));
    if (!declared || !followed) {
      this.validation.set({ ok: false, text: `Choisissez la personne retraitée que ${account.name} accompagne.` });
      return;
    }
    if (!confirm(`Valider ${account.name} comme ${declared.label} ${deName(followed.name)} ?`)) return;
    this.validating.set(account.id);
    this.validation.set(null);
    this.data.validate(account, declared.kind, followed.id).subscribe({
      next: () => {
        this.validating.set(null);
        this.validation.set({
          ok: true,
          text: `${account.name} est maintenant ${declared.label} ${deName(followed.name)}. Elle ou il doit se déconnecter puis se reconnecter pour voir ses données.`,
        });
        this.reload();
      },
      error: (e: { status?: number }) => {
        this.validating.set(null);
        this.validation.set({
          ok: false,
          text: e?.status === 403
            ? 'Votre compte n’a pas le droit de modifier les comptes (rôle manage-users de Keycloak) : réimportez le realm.'
            : 'La validation n’a pas abouti : Keycloak ne répond pas. Réessayez.',
        });
      },
    });
  }
  protected readonly seniors = computed(() => {
    const s = this.state();
    if (s.status !== 'ready') return [];
    const q = this.query().trim().toLocaleLowerCase('fr');
    return q ? s.seniors.filter((x) => `${x.name} ${x.username} ${x.email ?? ''}`.toLocaleLowerCase('fr').includes(q)) : s.seniors;
  });
  /** Noms affiches dans le journal d'audit a la place des identifiants. */
  protected readonly auditNames = computed(() => {
    const s = this.state();
    const names: Record<string, string> = { [this.auth.userId()]: 'Vous (administrateur)' };
    if (s.status === 'ready') for (const x of s.seniors) names[x.id] = x.name;
    return names;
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
