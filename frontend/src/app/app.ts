import { Component, signal, OnInit, ChangeDetectorRef } from '@angular/core';
import { Observable } from 'rxjs';
import { LoadingService } from './core/services/loading.service';
import { AuthService } from './core/services/auth.service';
import { CompanyService, CompanyInfo } from './core/services/company.service';
import { BreakpointObserver } from '@angular/cdk/layout';
import { MatSidenav } from '@angular/material/sidenav';
import { Router, NavigationEnd } from '@angular/router';
import { filter } from 'rxjs/operators';
import { ToastService } from './core/services/toast.service';
import { ThemePreference, ThemeService } from './core/services/theme.service';

@Component({
  selector: 'app-root',
  templateUrl: './app.component.html',
  standalone: false,
  styleUrls: ['./app.component.css'],
})
export class App implements OnInit {
  protected readonly title = signal('erp-frontend');
  year = new Date().getFullYear();
  loading$!: Observable<boolean>;
  isAuthRoute = false;
  companyInfo: CompanyInfo | null = null;
  currentPage = "Vue d'ensemble";

  // sidenav state
  sidenavMode: 'side' | 'over' = 'side';
  opened = true;
  collapsed = false; // icons-only collapsed state for desktop
  profileMenuOpen = false;

  constructor(
    private loadingService: LoadingService,
    private breakpoint: BreakpointObserver,
    private router: Router,
    private authService: AuthService,
    private companyService: CompanyService,
    private toastService: ToastService,
    public themeService: ThemeService,
    private cdr: ChangeDetectorRef
  ) {
    this.loading$ = this.loadingService.loading$;
    // Set initial auth route state in constructor to avoid timing issues
    this.checkAuthRoute(this.router.url);
  }

  ngOnInit(): void {
    // Listen to route changes
    this.router.events
      .pipe(filter((event) => event instanceof NavigationEnd))
      .subscribe((event: any) => {
        this.checkAuthRoute(event.url);
        this.currentPage = this.pageLabel(event.urlAfterRedirects || event.url);
        if (this.sidenavMode === 'over') this.opened = false;
        // Load company info only when not on auth pages and user is logged in
        if (!this.isAuthRoute && this.authService.isLoggedIn()) {
          this.loadCompanyInfo();
        }
        this.cdr.detectChanges();
      });

    this.breakpoint.observe(['(max-width: 800px)']).subscribe((s) => {
      const isMobile = s.matches;
      if (isMobile) {
        this.sidenavMode = 'over';
        this.opened = false;
        this.collapsed = false;
      } else {
        this.sidenavMode = 'side';
        this.opened = true;
      }
    });
  }

  toggleNavigation(sidenav: MatSidenav): void {
    if (this.sidenavMode === 'over') {
      this.opened = !this.opened;
      return;
    }
    this.collapsed = !this.collapsed;
  }

  logout(): void {
    this.profileMenuOpen = false;
    this.authService.logout();
  }

  toggleProfileMenu(): void {
    this.profileMenuOpen = !this.profileMenuOpen;
  }

  closeProfileMenu(): void {
    this.profileMenuOpen = false;
  }

  showHelp(): void {
    this.profileMenuOpen = false;
    this.toastService.show("Pour obtenir de l'aide, contactez votre administrateur.");
  }

  setTheme(theme: ThemePreference): void {
    this.themeService.setTheme(theme);
  }

  isManager(): boolean {
    return this.authService.isManager();
  }

  isAdmin(): boolean {
    return this.authService.hasRole('ADMIN');
  }

  username(): string {
    return this.authService.getUsername();
  }

  role(): string {
    return this.authService.getRole() || '';
  }

  roleLabel(): string {
    const labels: Record<string, string> = { ADMIN: 'Administrateur', MANAGER: 'Manager', CASHIER: 'Caissier' };
    return labels[this.role()] || this.role();
  }

  userInitial(): string {
    return (this.username().trim().charAt(0) || 'U').toUpperCase();
  }

  loadCompanyInfo(): void {
    this.companyService.getCompanyInfo().subscribe({
      next: (info) => {
        this.companyInfo = info;
        this.cdr.detectChanges();
      },
      error: (err) => {
        console.error('Failed to load company info:', err);
      },
    });
  }

  private checkAuthRoute(url: string): void {
    // Check if current route is an auth route (login, register, etc.)
    // Pages sans barre latérale ERP : connexion et boutique en ligne (qui a son propre gabarit)
    this.isAuthRoute = url.includes('/auth') || url.startsWith('/boutique') || url === '/' || url === '';
  }

  private pageLabel(url: string): string {
    const labels: Array<[string, string]> = [
      ['/sales/pos', 'Caisse'], ['/sales', 'Ventes et factures'], ['/purchases', 'Achats'],
      ['/inventory/categories', 'Catégories'], ['/inventory', 'Produits'], ['/clients', 'Clients'],
      ['/analytics', 'Rapports'], ['/ai', 'IA : prévisions'], ['/users', 'Utilisateurs'],
      ['/company', 'Entreprise'], ['/dashboard', "Vue d'ensemble"],
    ];
    return labels.find(([path]) => url.startsWith(path))?.[1] || "Vue d'ensemble";
  }
}
