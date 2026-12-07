import { ChangeDetectorRef, Component, OnInit } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { SaleService, SaleView } from '../../core/services/sale.service';
import { environment } from '../../../environments/environment';
import { CompanyInfo, CompanyService } from '../../core/services/company.service';
import { Client, ClientService } from '../../core/services/client.service';

@Component({
  selector: 'app-invoice',
  templateUrl: './invoice.component.html',
  styleUrls: ['./invoice.component.css'],
  standalone: false,
})
export class InvoiceComponent implements OnInit {
  sale: SaleView | null = null;
  client: Client | null = null;
  company: Partial<CompanyInfo> & { name: string; address: string; nif: string } = environment.company;

  constructor(private route: ActivatedRoute, private saleService: SaleService, private cdr: ChangeDetectorRef,
              private companyService: CompanyService, private clientService: ClientService) {}

  ngOnInit(): void {
    // En-tête de la facture : informations de l'entreprise enregistrées en base (sales-service)
    this.companyService.getCompanyInfo().subscribe((c) => {
      this.company = c;
      this.cdr.detectChanges();
    });
    const id = Number(this.route.snapshot.paramMap.get('id'));
    if (id) {
      this.loadSale(id);
    }
  }

  loadSale(id: number): void {
    this.saleService.getSaleById(id).subscribe((data) => {
      this.sale = data;
      this.cdr.detectChanges();
      // Coordonnées complètes du client (matricule fiscal, adresse) pour le bloc « Facturé à »
      if (data.client?.id) {
        this.clientService.getClientById(data.client.id).subscribe({
          next: (c) => { this.client = c; this.cdr.detectChanges(); },
          error: () => { /* le nom suffit si le client n'est plus lisible */ },
        });
      }
    });
  }

  vatPercent(): number {
    const rate = this.sale?.items?.[0]?.vatRate;
    return Math.round((rate ?? 0.19) * 100);
  }

  statusLabel(): string {
    return this.sale?.status === 'ANNULEE' ? 'Annulée' : 'Validée';
  }

  fiscalLabel(): string {
    switch (this.sale?.fiscalStatus) {
      case 'DECLAREE':
        return 'Déclarée';
      case 'REJETEE':
        return 'Rejetée';
      case 'EN_ATTENTE_DECLARATION':
        return 'En attente de déclaration';
      default:
        return 'Non déclarée';
    }
  }

  /** Montant TTC en toutes lettres, comme sur une facture tunisienne : « … dinars et … millimes ». */
  amountInWords(): string {
    const total = Math.round((this.sale?.totalTtc ?? 0) * 1000);
    const dinars = Math.floor(total / 1000);
    const millimes = total % 1000;
    let text = `${InvoiceComponent.words(dinars)} dinar${dinars > 1 ? 's' : ''}`;
    if (millimes > 0) {
      text += ` et ${InvoiceComponent.words(millimes)} millime${millimes > 1 ? 's' : ''}`;
    }
    return text.charAt(0).toUpperCase() + text.slice(1);
  }

  printInvoice(): void {
    window.print();
  }

  // ------------------------------ nombres en lettres (français) ------------------------------

  private static readonly UNITS = ['zéro', 'un', 'deux', 'trois', 'quatre', 'cinq', 'six', 'sept', 'huit', 'neuf', 'dix',
    'onze', 'douze', 'treize', 'quatorze', 'quinze', 'seize'];
  private static readonly TENS = ['', '', 'vingt', 'trente', 'quarante', 'cinquante', 'soixante'];

  private static below100(n: number): string {
    if (n <= 16) return InvoiceComponent.UNITS[n];
    if (n < 20) return 'dix-' + InvoiceComponent.UNITS[n - 10];
    if (n < 70) {
      const t = Math.floor(n / 10), u = n % 10;
      const tens = InvoiceComponent.TENS[t];
      return u === 0 ? tens : u === 1 ? `${tens} et un` : `${tens}-${InvoiceComponent.UNITS[u]}`;
    }
    if (n < 80) return n === 71 ? 'soixante et onze' : 'soixante-' + InvoiceComponent.below100(n - 60);
    if (n === 80) return 'quatre-vingts';
    return 'quatre-vingt-' + InvoiceComponent.below100(n - 80);
  }

  private static below1000(n: number): string {
    const h = Math.floor(n / 100), r = n % 100;
    if (h === 0) return InvoiceComponent.below100(r);
    const hundreds = h === 1 ? 'cent' : `${InvoiceComponent.UNITS[h]} cent${r === 0 ? 's' : ''}`;
    return r === 0 ? hundreds : `${hundreds} ${InvoiceComponent.below100(r)}`;
  }

  static words(n: number): string {
    if (n === 0) return 'zéro';
    const parts: string[] = [];
    const millions = Math.floor(n / 1_000_000);
    const thousands = Math.floor((n % 1_000_000) / 1000);
    const rest = n % 1000;
    if (millions) parts.push(`${InvoiceComponent.below1000(millions)} million${millions > 1 ? 's' : ''}`);
    if (thousands) parts.push(thousands === 1 ? 'mille' : `${InvoiceComponent.below1000(thousands).replace(/cents$/, 'cent')} mille`);
    if (rest) parts.push(InvoiceComponent.below1000(rest));
    return parts.join(' ');
  }
}
