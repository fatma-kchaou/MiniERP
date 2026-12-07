import { Component, ElementRef, HostListener, OnDestroy, OnInit, ViewChild, effect, signal } from '@angular/core';
import { AiAssistantService } from '../../../core/services/ai-assistant.service';

interface AiSuggestion { icon: string; title: string; question: string; }

@Component({
  selector: 'app-ai-assistant',
  templateUrl: './ai-assistant.component.html',
  styleUrls: ['./ai-assistant.component.css'],
  standalone: false,
})
export class AiAssistantComponent implements OnInit, OnDestroy {
  @ViewChild('questionInput') questionInput?: ElementRef<HTMLTextAreaElement>;
  @ViewChild('trigger') trigger?: ElementRef<HTMLButtonElement>;
  @ViewChild('body') body?: ElementRef<HTMLDivElement>;

  readonly suggestions: AiSuggestion[] = [
    { icon: 'bar_chart', title: 'Analyser mes ventes', question: 'Quel est mon chiffre d\'affaires ce mois-ci ?' },
    { icon: 'inventory_2', title: 'Vérifier mes stocks', question: 'Quels produits sont sous leur seuil de stock ?' },
    { icon: 'shopping_cart', title: 'Anticiper mes achats', question: 'Quels produits dois-je réapprovisionner ?' },
    { icon: 'description', title: 'Résumer mon activité', question: 'Résume mon activité de cette semaine.' },
  ];

  /** Vrai quand un formulaire (tiroir ou fenêtre) est ouvert : le bouton se cache pour ne rien masquer. */
  readonly formOpen = signal(false);
  private observer?: MutationObserver;

  ngOnInit(): void {
    const check = () => this.formOpen.set(!!document.querySelector('.drawer-backdrop, .backdrop, .cdk-overlay-backdrop'));
    this.observer = new MutationObserver(check);
    this.observer.observe(document.body, { childList: true, subtree: true });
    check();
  }

  ngOnDestroy(): void {
    this.observer?.disconnect();
  }

  constructor(public assistant: AiAssistantService) {
    // Nouveau message ou « en cours » : on descend en bas de la conversation.
    effect(() => {
      this.assistant.messages();
      this.assistant.sending();
      setTimeout(() => {
        const el = this.body?.nativeElement;
        if (el) el.scrollTop = el.scrollHeight;
      });
    });
  }

  open(): void {
    this.assistant.show();
    setTimeout(() => this.questionInput?.nativeElement.focus(), 260);
  }

  close(): void {
    this.assistant.hide();
    setTimeout(() => this.trigger?.nativeElement.focus());
  }

  choose(question: string): void {
    this.assistant.setDraft(question);
    setTimeout(() => {
      const input = this.questionInput?.nativeElement;
      if (input) { input.focus(); input.setSelectionRange(input.value.length, input.value.length); this.resize(input); }
    });
  }

  updateDraft(event: Event): void {
    const input = event.target as HTMLTextAreaElement;
    this.assistant.setDraft(input.value);
    this.resize(input);
  }

  /** Entrée = envoyer ; Maj + Entrée = nouvelle ligne. */
  onKeydown(event: KeyboardEvent): void {
    if (event.key === 'Enter' && !event.shiftKey) {
      event.preventDefault();
      this.send();
    }
  }

  send(): void {
    if (!this.assistant.canSend()) return;
    this.assistant.send();
    const input = this.questionInput?.nativeElement;
    if (input) { input.value = ''; this.resize(input); }
  }

  statusText(): string {
    if (!this.assistant.allowed()) return 'Réservé aux rôles ADMIN et MANAGER';
    if (this.assistant.sending()) return 'Analyse de vos données…';
    const online = this.assistant.geminiOnline();
    if (online === false) return 'Connecté · mode secours (Gemini indisponible)';
    return online ? 'Assistant connecté · Gemini' : 'Assistant connecté';
  }

  statusClass(): string {
    if (!this.assistant.allowed()) return 'off';
    return this.assistant.geminiOnline() === false ? 'degraded' : 'on';
  }

  private resize(input: HTMLTextAreaElement): void {
    input.style.height = 'auto';
    input.style.height = `${Math.min(input.scrollHeight, 150)}px`;
  }

  @HostListener('document:keydown.escape')
  onEscape(): void { if (this.assistant.open()) this.close(); }
}
