import { Component, OnInit, ChangeDetectorRef } from '@angular/core';
import { ProductService, Product } from '../../core/services/product.service';
import { SaleService, SaleDTO } from '../../core/services/sale.service';
import { ClientService, Client } from '../../core/services/client.service';
import { Router } from '@angular/router';
import { ToastService } from '../../core/services/toast.service';

interface CartItem {
  product: Product;
  quantity: number;
  subTotal: number; // HT de la ligne
}

@Component({
  selector: 'app-pos',
  templateUrl: './pos.component.html',
  styleUrls: ['./pos.component.css'],
  standalone: false,
})
export class PosComponent implements OnInit {
  products: Product[] = [];
  filteredProducts: Product[] = [];
  clients: Client[] = [];  // Available clients
  selectedClientId: number | null = null;  // Selected client for sale
  cart: CartItem[] = [];
  searchTerm: string = '';
  barcodeInput: string = '';
  totalHt: number = 0;
  totalTva: number = 0;
  totalTtc: number = 0;
  submitting = false;
  catalogLoading = true;
  catalogError = false;
  clientsLoading = true;
  clientsError = false;
  selectedCategory = '';
  addedProductId: number | null = null;
  // Mêmes règles que sales-service (FISCAL_VAT_RATE, FISCAL_STAMP_DUTY) : aperçu seulement,
  // le montant officiel est celui calculé par le serveur.
  readonly vatRate = 0.19;
  readonly stampDuty = 1.0;

  constructor(
    private productService: ProductService,
    private saleService: SaleService,
    private clientService: ClientService,  // Added
    private router: Router,
    private cdr: ChangeDetectorRef,
    private toast: ToastService
  ) {}

  ngOnInit(): void {
    this.loadProducts();
    this.loadClients();  // Load available clients
  }

  loadProducts(): void {
    this.catalogLoading = true;
    this.catalogError = false;
    this.productService.getAllProducts().subscribe({
      next: (data) => {
        this.products = data;
        this.filterProducts();
        this.catalogLoading = false;
        this.cdr.detectChanges();
      },
      error: () => {
        this.catalogLoading = false;
        this.catalogError = true;
        this.toast.error('Impossible de charger le catalogue');
        this.cdr.detectChanges();
      }
    });
  }

  loadClients(): void {
    this.clientService.getAllClients().subscribe({
      next: (data) => {
        this.clients = data;
        this.clientsLoading = false;
        this.clientsError = false;
        this.cdr.detectChanges();
      },
      error: (err) => {
        this.clientsLoading = false;
        this.clientsError = true;
        console.error('Error loading clients:', err);
        this.toast.error('Impossible de charger les clients');
      }
    });
  }

  filterProducts(): void {
    const term = this.searchTerm.trim().toLowerCase();
    this.filteredProducts = this.products.filter(
      (p) =>
        (!this.selectedCategory || (p.category?.name || 'Général') === this.selectedCategory) &&
        (!term || p.name.toLowerCase().includes(term) ||
        (p.sku || '').toLowerCase().includes(term) ||
        (p.category?.name || '').toLowerCase().includes(term))
    );
  }

  get categories(): string[] {
    return [...new Set(this.products.map((product) => product.category?.name || 'Général'))].sort((a, b) => a.localeCompare(b));
  }

  selectCategory(category: string): void {
    this.selectedCategory = category;
    this.filterProducts();
  }

  onBarcodeScanned(): void {
    if (!this.barcodeInput || this.barcodeInput.trim() === '') {
      return;
    }

    const barcode = this.barcodeInput.trim();

    this.productService.getProductByBarcode(barcode).subscribe({
      next: (product) => {
        if (product) {
          this.addToCart(product);
          this.toast.success(`${product.name} ajouté au panier`);
          this.barcodeInput = ''; // Clear the input
        } else {
          this.toast.error(`Aucun produit avec le code ${barcode}`);
          this.barcodeInput = '';
        }
      },
      error: (err) => {
        console.error('Error fetching product by barcode:', err);
        this.toast.error(`Aucun produit avec le code ${barcode}`);
        this.barcodeInput = '';
      },
    });
  }

  addToCart(product: Product): void {
    if (product.stockQuantity <= 0) {
      this.toast.error('Rupture de stock');
      return;
    }
    const existingItem = this.cart.find((item) => item.product.id === product.id);
    if (existingItem) {
      if (existingItem.quantity + 1 > product.stockQuantity) {
        this.toast.error('Stock insuffisant');
        return;
      }
      existingItem.quantity++;
      this.recalculateItemTotals(existingItem);
    } else {
      this.cart.push({ product, quantity: 1, subTotal: product.price });
    }
    this.calculateTotal();
    this.addedProductId = product.id ?? null;
    window.setTimeout(() => { if (this.addedProductId === product.id) this.addedProductId = null; }, 420);
  }

  clearCart(): void {
    if (!this.cart.length || window.confirm('Vider le panier en cours ?')) {
      this.cart = [];
      this.calculateTotal();
    }
  }

  productIcon(product: Product): string {
    const category = (product.category?.name || '').toLowerCase();
    if (category.includes('aliment') || category.includes('épicer')) return 'local_cafe';
    if (category.includes('informat') || category.includes('électron')) return 'devices';
    if (category.includes('audio')) return 'headphones';
    if (category.includes('télé')) return 'smartphone';
    if (category.includes('maison')) return 'home';
    return 'inventory_2';
  }

  removeFromCart(index: number): void {
    this.cart.splice(index, 1);
    this.calculateTotal();
  }

  updateQuantity(index: number, change: number): void {
    const item = this.cart[index];
    const newQuantity = item.quantity + change;
    if (newQuantity <= 0) {
      this.removeFromCart(index);
      return;
    }
    if (newQuantity > item.product.stockQuantity) {
      this.toast.error('Stock insuffisant');
      return;
    }
    item.quantity = newQuantity;
    this.recalculateItemTotals(item);
    this.calculateTotal();
  }

  recalculateItemTotals(item: CartItem): void {
    item.subTotal = item.product.price * item.quantity;
  }

  calculateTotal(): void {
    this.totalHt = this.cart.reduce((sum, item) => sum + item.subTotal, 0);
    this.totalTva = this.totalHt * this.vatRate;
    this.totalTtc = this.cart.length ? this.totalHt + this.totalTva + this.stampDuty : 0;
  }

  /**
   * POST /api/v1/sales via la gateway. Côté serveur, sales-service appelle :
   *  - inventory-service en gRPC (GetProduct pour le prix, ReserveStock pour le stock) ;
   *  - analytics-service en gRPC (RecordSale) ;
   *  - einvoice-service en SOAP (DeclarerFacture).
   */
  checkout(): void {
    if (this.cart.length === 0) {
      this.toast.error('Le panier est vide');
      return;
    }
    if (!this.selectedClientId) {
      this.toast.error('Choisissez un client avant de valider');
      return;
    }
    const saleDTO: SaleDTO = {
      clientId: this.selectedClientId,
      items: this.cart.map((item) => ({ productId: item.product.id!, quantity: item.quantity })),
    };
    this.submitting = true;
    this.saleService.createSale(saleDTO).subscribe({
      next: (sale) => {
        this.submitting = false;
        this.cart = [];
        this.calculateTotal();
        this.toast.success(`Vente ${sale.invoiceNumber} enregistrée : ${sale.totalTtc.toFixed(3)} TND TTC`);
        if (sale.fiscalStatus === 'DECLAREE') {
          this.toast.success(`Facture déclarée (SOAP) : ${sale.declarationNumber}`, 6000);
        } else if (sale.fiscalStatus === 'REJETEE') {
          this.toast.error(`Facture rejetée par la plateforme fiscale : ${sale.fiscalMessage}`, 9000);
        } else if (sale.fiscalStatus === 'EN_ATTENTE_DECLARATION') {
          this.toast.show('Plateforme fiscale indisponible : déclaration à relancer depuis l\'historique', 'info', 8000);
        }
        this.loadProducts();   // stock mis à jour par gRPC ReserveStock
        this.router.navigate(['/sales/invoice', sale.id]);
      },
      error: (err) => {
        this.submitting = false;
        console.error('Sale error:', err);
        const fields = err.error?.fieldErrors;
        if (fields) {
          Object.entries(fields).forEach(([k, v]) => this.toast.error(`${k} : ${v}`));
        } else {
          // 409 stock insuffisant, 404 produit inconnu, 503/504 inventory indisponible (messages du serveur)
          this.toast.error(err.error?.message || 'La vente a échoué. Réessayez.');
        }
      },
    });
  }
}
