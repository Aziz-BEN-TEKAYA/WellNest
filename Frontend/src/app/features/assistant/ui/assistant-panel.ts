import { ChangeDetectionStrategy, Component, ElementRef, inject, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Icon } from '../../../shared/ui';
import { AssistantDataService, AssistantReply } from '../data-access/assistant.data';

interface Message {
  from: 'me' | 'assistant';
  text: string;
  reply?: AssistantReply;
}

/** Reconnaissance vocale du navigateur (Chrome, Edge) : absente ailleurs, le micro est alors masque. */
interface Recognition {
  lang: string;
  interimResults: boolean;
  onresult: ((event: { results: ArrayLike<ArrayLike<{ transcript: string }>> }) => void) | null;
  onend: (() => void) | null;
  start(): void;
}
type RecognitionCtor = new () => Recognition;

/**
 * Assistant du retraite (« Une question ? »), present sur toutes les pages.
 * Il comprend la question (modele de MS7), repond avec les donnees de la personne, peut lire sa reponse
 * a voix haute et ecouter la question au micro. Urgences : numeros affiches tout de suite.
 */
@Component({
  selector: 'wn-assistant-panel',
  imports: [FormsModule, RouterLink, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (!open()) {
      <button type="button" class="wn-btn launcher" (click)="show()" aria-haspopup="dialog">
        <wn-icon name="help" /> Une question ?
      </button>
    } @else {
      <section class="panel" role="dialog" aria-label="Assistant WellNest">
        <header>
          <h2>Assistant WellNest</h2>
          <button type="button" class="wn-btn wn-btn--outline wn-btn--small" (click)="open.set(false)">Fermer</button>
        </header>
        <div class="messages" aria-live="polite" #list>
          <p class="hint">Posez votre question avec vos mots, ou touchez une question ci-dessous.
            Je ne remplace pas votre médecin.</p>
          @for (m of messages(); track $index) {
            @if (m.from === 'me') {
              <p class="me">{{ m.text }}</p>
            } @else {
              <div class="bot" [class.urgent]="m.reply?.kind === 'EMERGENCY'">
                <p>{{ m.text }}</p>
                @if (m.reply; as r) {
                  @if (r.details.length) {
                    <ul>@for (d of r.details; track $index) { <li>{{ d }}</li> }</ul>
                  }
                  <div class="actions">
                    @if (r.kind === 'EMERGENCY') {
                      <a class="wn-btn" href="tel:190"><wn-icon name="phone" /> Appeler le 190</a>
                    }
                    @for (l of r.links; track l.path) {
                      <a class="wn-btn wn-btn--outline wn-btn--small" [routerLink]="l.path" (click)="open.set(false)">{{ l.label }}</a>
                    }
                    @if (canSpeak) {
                      <button type="button" class="wn-btn wn-btn--outline wn-btn--small" (click)="speak(r)">
                        <wn-icon name="volume" /> Écouter
                      </button>
                    }
                  </div>
                }
              </div>
            }
          }
          @if (busy()) { <p class="bot" role="status">Je cherche…</p> }
        </div>
        <div class="chips">
          @for (q of suggestions(); track q) {
            <button type="button" class="chip" (click)="send(q)" [disabled]="busy()">{{ q }}</button>
          }
        </div>
        <form (ngSubmit)="send(draft)">
          <label class="sr-only" for="assistant-question">Votre question</label>
          <input id="assistant-question" name="question" [(ngModel)]="draft" maxlength="300" autocomplete="off"
                 placeholder="Écrivez votre question…" />
          @if (recognitionCtor) {
            <button type="button" class="wn-btn wn-btn--outline" (click)="listen()" [disabled]="listening()"
                    [attr.aria-label]="listening() ? 'Je vous écoute' : 'Parler'">
              {{ listening() ? 'J’écoute…' : 'Parler' }}
            </button>
          }
          <button type="submit" class="wn-btn" [disabled]="busy() || !draft.trim()">Envoyer</button>
        </form>
      </section>
    }
  `,
  styles: `
    :host { position: fixed; right: 1.25rem; bottom: 1.25rem; z-index: 20; }
    .launcher { box-shadow: var(--wn-shadow); padding: .9rem 1.3rem; font-size: 1.05em; }
    .panel { width: min(26rem, calc(100vw - 2rem)); max-height: min(40rem, calc(100vh - 2.5rem)); display: flex; flex-direction: column;
      background: var(--wn-surface); border: 1px solid var(--wn-border-strong); border-radius: var(--wn-radius); box-shadow: var(--wn-shadow); }
    header { display: flex; align-items: center; justify-content: space-between; gap: 1rem; padding: .8rem 1rem; border-bottom: 1px solid var(--wn-border); }
    h2 { margin: 0; font-size: 1.15em; }
    .messages { flex: 1; overflow-y: auto; padding: 1rem; display: flex; flex-direction: column; gap: .7rem; }
    .messages p, ul { margin: 0; }
    .hint { color: var(--wn-text-muted); }
    .me { align-self: flex-end; max-width: 85%; background: var(--wn-primary); color: var(--wn-on-primary); padding: .6rem .9rem; border-radius: 1rem 1rem .25rem 1rem; }
    .bot { align-self: flex-start; max-width: 92%; background: var(--wn-surface-alt); padding: .7rem .9rem; border-radius: 1rem 1rem 1rem .25rem; display: grid; gap: .5rem; }
    .bot ul { padding-left: 1.2rem; }
    .urgent { background: var(--wn-warning-bg); color: var(--wn-warning-text); border: 2px solid currentColor; font-weight: 600; }
    .actions { display: flex; flex-wrap: wrap; gap: .4rem; }
    .chips { display: flex; gap: .4rem; padding: 0 1rem .6rem; overflow-x: auto; }
    .chip { flex: none; white-space: nowrap; border: 1px solid var(--wn-primary); background: var(--wn-primary-soft); color: var(--wn-text); border-radius: 999px; padding: .45rem .8rem; font: inherit; cursor: pointer; }
    form { display: flex; flex-wrap: wrap; gap: .4rem; padding: .8rem 1rem; border-top: 1px solid var(--wn-border); }
    input { flex: 1 1 12rem; min-width: 0; font: inherit; padding: .6rem .7rem; border: 1px solid var(--wn-border-strong); border-radius: .5rem; }
    @media (max-width: 480px) {
      :host { right: .5rem; bottom: .5rem; left: .5rem; display: flex; justify-content: flex-end; }
      .panel { width: 100%; max-height: calc(100vh - 1rem); }
      form .wn-btn { flex: 1; }
    }
    .sr-only { position: absolute; width: 1px; height: 1px; overflow: hidden; clip: rect(0 0 0 0); }
  `,
})
export class AssistantPanel {
  private readonly data = inject(AssistantDataService);
  private readonly list = viewChild<ElementRef<HTMLElement>>('list');

  protected readonly open = signal(false);
  protected readonly busy = signal(false);
  protected readonly listening = signal(false);
  protected readonly messages = signal<Message[]>([]);
  protected readonly suggestions = signal<string[]>([]);
  protected draft = '';

  protected readonly canSpeak = typeof window !== 'undefined' && 'speechSynthesis' in window;
  protected readonly recognitionCtor: RecognitionCtor | undefined = (() => {
    const w = (typeof window !== 'undefined' ? window : {}) as Record<string, unknown>;
    return (w['SpeechRecognition'] ?? w['webkitSpeechRecognition']) as RecognitionCtor | undefined;
  })();

  protected show(): void {
    this.open.set(true);
    if (!this.suggestions().length) {
      this.data.questions().subscribe((q) => this.suggestions.set(q));
    }
  }

  protected send(text: string): void {
    const message = text.trim();
    if (!message || this.busy()) return;
    this.draft = '';
    this.busy.set(true);
    this.messages.update((m) => [...m, { from: 'me', text: message }]);
    this.scroll();
    this.data.ask(message).subscribe((reply) => {
      this.messages.update((m) => [...m, { from: 'assistant', text: reply.text, reply }]);
      if (reply.suggestions.length) this.suggestions.set(reply.suggestions);
      this.busy.set(false);
      this.scroll();
    });
  }

  protected speak(reply: AssistantReply): void {
    speechSynthesis.cancel();
    const utterance = new SpeechSynthesisUtterance([reply.text, ...reply.details].join('. '));
    utterance.lang = 'fr-FR';
    utterance.rate = 0.9;
    speechSynthesis.speak(utterance);
  }

  protected listen(): void {
    if (!this.recognitionCtor) return;
    const recognition = new this.recognitionCtor();
    recognition.lang = 'fr-FR';
    recognition.interimResults = false;
    recognition.onresult = (event) => this.send(event.results[0][0].transcript);
    recognition.onend = () => this.listening.set(false);
    this.listening.set(true);
    recognition.start();
  }

  private scroll(): void {
    setTimeout(() => {
      const el = this.list()?.nativeElement;
      if (el) el.scrollTop = el.scrollHeight;
    });
  }
}
