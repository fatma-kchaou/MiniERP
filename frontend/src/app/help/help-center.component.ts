import { Component, ElementRef, HostListener, OnDestroy, OnInit, ViewChild } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { Subscription } from 'rxjs';
import { AuthService } from '../core/services/auth.service';
import { HELP_ARTICLES, HelpArticle } from './help-content';

@Component({ selector:'app-help-center', templateUrl:'./help-center.component.html', styleUrls:['./help-center.component.css'], standalone:false })
export class HelpCenterComponent implements OnInit, OnDestroy {
  @ViewChild('searchInput') searchInput?: ElementRef<HTMLInputElement>;
  readonly articles = HELP_ARTICLES;
  query = '';
  active?: HelpArticle;
  private routeSub?: Subscription;

  constructor(private route: ActivatedRoute, private router: Router, private auth: AuthService) {}

  ngOnInit(): void {
    this.routeSub = this.route.paramMap.subscribe(params => {
      const slug = params.get('slug');
      this.active = slug ? this.visibleArticles.find(article => article.slug === slug) : undefined;
      if (slug && !this.active) this.router.navigate(['/help']);
      window.scrollTo({ top:0, behavior:'smooth' });
    });
  }
  ngOnDestroy(): void { this.routeSub?.unsubscribe(); }

  get visibleArticles(): HelpArticle[] {
    const role = this.auth.getRole();
    return this.articles.filter(article => !article.roles || !!role && article.roles.includes(role));
  }
  get results(): HelpArticle[] {
    const term = this.normalize(this.query.trim());
    if (!term) return this.visibleArticles;
    return this.visibleArticles.filter(article => this.normalize([
      article.title, article.description, article.heading, ...article.keywords,
      ...article.prerequisites, ...article.steps, article.verification, article.tip, article.warning || ''
    ].join(' ')).includes(term));
  }
  open(article: HelpArticle): void { this.router.navigate(['/help', article.slug]); }
  home(): void { this.query=''; this.router.navigate(['/help']); }
  previous(): HelpArticle | undefined { const i=this.visibleArticles.findIndex(a=>a.slug===this.active?.slug); return i>0 ? this.visibleArticles[i-1] : undefined; }
  next(): HelpArticle | undefined { const i=this.visibleArticles.findIndex(a=>a.slug===this.active?.slug); return i>=0 && i<this.visibleArticles.length-1 ? this.visibleArticles[i+1] : undefined; }
  trackBySlug(_: number, article: HelpArticle): string { return article.slug; }
  scrollTo(id: string): void { document.getElementById(id)?.scrollIntoView({ behavior:'smooth', block:'start' }); }
  private normalize(value:string):string { return value.normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase(); }

  @HostListener('document:keydown', ['$event'])
  onShortcut(event: KeyboardEvent): void {
    if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase()==='k') {
      event.preventDefault();
      if (this.active) { this.home(); setTimeout(()=>this.searchInput?.nativeElement.focus()); }
      else this.searchInput?.nativeElement.focus();
    }
  }
}
