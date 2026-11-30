import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { Icon, IconName } from './icon';

export type NoticeVariant = 'warning' | 'success' | 'info';

/**
 * Encadre d'information (jaune = a surveiller, vert = bonne nouvelle, menthe = idee).
 * Le texte va dans <ng-content>, un bouton eventuel dans <ng-content select="[action]">.
 */
@Component({
  selector: 'wn-notice',
  imports: [Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { '[attr.data-variant]': 'variant()', role: 'note' },
  template: `
    <wn-icon class="icon" [name]="resolvedIcon()" />
    <div class="body">
      @if (title()) {
        <p class="title">{{ title() }}</p>
      }
      <div class="text"><ng-content /></div>
    </div>
    <ng-content select="[action]" />
  `,
  styles: `
    :host {
      display: flex; align-items: center; gap: .9rem; padding: 1rem 1.25rem;
      border-radius: var(--wn-radius); margin: 1.5rem 0;
      background: var(--wn-success-bg); color: var(--wn-success-text);
    }
    :host([data-variant='warning']) { background: var(--wn-warning-bg); color: var(--wn-warning-text); }
    .icon { align-self: flex-start; margin-top: .2rem; }
    .body { flex: 1; }
    .title { margin: 0 0 .25rem; font-weight: 800; }
    .text { color: var(--wn-text); font-size: .9rem; }
    .text ::ng-deep p { margin: 0; }
  `,
})
export class Notice {
  readonly variant = input<NoticeVariant>('info');
  readonly title = input<string>();
  readonly icon = input<IconName>();
  protected readonly resolvedIcon = computed<IconName>(
    () => this.icon() ?? (this.variant() === 'success' ? 'check' : this.variant() === 'warning' ? 'info' : 'leaf'),
  );
}
