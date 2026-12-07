import { Component, inject, input, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { ShopApiService } from '../shop-api.service';
import { Order, apiMessage } from '../shop.models';
import { ToastService } from '../../core/services/toast.service';

/** Bloc détail d'une commande (réutilisé par la confirmation et l'historique). */
@Component({
  selector: 'shop-order-detail',
  imports: [DecimalPipe, DatePipe],
  template: `
    <div class="order">
      <div class="order-head">
        <div>
          <strong>Commande {{ order().orderNumber }}</strong>
          <small>{{ order().orderDate | date: 'dd/MM/yyyy à HH:mm' }}</small>
        </div>
        <span class="status" [class.status-off]="order().status === 'ANNULEE'">
          {{ order().status === 'ANNULEE' ? 'Annulée' : 'Confirmée' }}
        </span>
      </div>
      <table>
        @for (i of order().items; track i.productId) {
          <tr><td>{{ i.quantity }} × {{ i.productName }}</td><td>{{ i.lineHt | number: '1.3-3' }} HT</td></tr>
        }
        <tr class="muted"><td>TVA</td><td>{{ order().totalTva | number: '1.3-3' }}</td></tr>
        <tr class="muted"><td>Timbre fiscal</td><td>{{ order().stampDuty | number: '1.3-3' }}</td></tr>
        <tr class="total"><td>Total TTC</td><td>{{ order().totalTtc | number: '1.3-3' }} DT</td></tr>
      </table>
      <div class="order-foot">
        <span><span class="material-icons">place</span>{{ order().deliveryName }} — {{ order().address }}</span>
        <span class="fiscal">
          <span class="material-icons">receipt_long</span>
          @switch (order().fiscalStatus) {
            @case ('DECLAREE') { Facture déclarée ({{ order().declarationNumber }}) }
            @case ('REJETEE') { Déclaration de facture refusée }
            @default { Déclaration de facture en attente }
          }
        </span>
      </div>
    </div>
  `,
})
export class OrderDetailComponent {
  order = input.required<Order>();
}

/** Page de confirmation après validation du panier. */
@Component({
  selector: 'shop-confirmation',
  imports: [RouterLink, OrderDetailComponent],
  template: `
    <div class="shop-container narrow">
      @if (order(); as o) {
        <div class="confirm">
          <span class="material-icons">check_circle</span>
          <span class="confirm-kicker">Commande enregistrée</span>
          <h1>Merci pour votre commande.</h1>
          <p>Votre commande <strong>{{ o.orderNumber }}</strong> a bien été enregistrée.</p>
        </div>
        <shop-order-detail [order]="o" />
        <div class="confirm-actions">
          <a class="btn" routerLink="/boutique/mes-commandes">Voir mes commandes</a>
          <a class="link-btn" routerLink="/boutique/catalogue">Continuer mes achats</a>
        </div>
      } @else if (error()) {
        <div class="empty"><span class="material-icons">error_outline</span><h3>{{ error() }}</h3>
          <a class="btn" routerLink="/boutique/mes-commandes">Mes commandes</a></div>
      }
    </div>
  `,
})
export class ConfirmationPage {
  id = input.required<string>();
  order = signal<Order | null>(null);
  error = signal('');
  private api = inject(ShopApiService);

  ngOnInit(): void {
    this.api.order(Number(this.id())).subscribe({
      next: (o) => this.order.set(o),
      error: (e) => this.error.set(e?.status === 404 ? 'Commande introuvable' : apiMessage(e)),
    });
  }
}

/** Historique des commandes du client connecté, avec annulation. */
@Component({
  selector: 'shop-orders',
  imports: [RouterLink, OrderDetailComponent],
  template: `
    <div class="shop-container narrow">
      <header class="editorial-head"><span>Espace client · Vos achats</span><h1>Mes commandes.</h1><p>Retrouvez vos commandes et leur statut réel.</p></header>
      <div class="orders-count">{{ orders()?.length || 0 }} commande(s)</div>
      @if (error()) { <div class="shop-alert"><span class="material-icons">cloud_off</span>{{ error() }}</div> }
      @if (orders(); as list) {
        @for (o of list; track o.id) {
          <shop-order-detail [order]="o" />
          @if (o.status === 'CONFIRMEE') {
            <div class="order-actions">
              <button type="button" class="link-btn danger" [disabled]="busy() === o.id" (click)="cancel(o)">Annuler cette commande</button>
            </div>
          }
        } @empty {
          <div class="empty">
            <span class="material-icons">receipt_long</span>
            <h3>Aucune commande pour le moment</h3>
            <a class="btn" routerLink="/boutique/catalogue">Commencer mes achats</a>
          </div>
        }
      } @else if (!error()) {
        <div class="order pc-skeleton"></div>
      }
    </div>
  `,
})
export class OrdersPage {
  private api = inject(ShopApiService);
  private toast = inject(ToastService);
  orders = signal<Order[] | null>(null);
  error = signal('');
  busy = signal<number | null>(null);

  ngOnInit(): void {
    this.api.myOrders().subscribe({
      next: (o) => this.orders.set(o),
      error: (e) => this.error.set(apiMessage(e, 'Impossible de charger vos commandes')),
    });
  }

  cancel(o: Order): void {
    if (!confirm(`Annuler la commande ${o.orderNumber} ?`)) return;
    this.busy.set(o.id);
    this.api.cancelOrder(o.id).subscribe({
      next: (updated) => {
        this.busy.set(null);
        this.orders.set((this.orders() ?? []).map((x) => (x.id === updated.id ? updated : x)));
        this.toast.success('Commande annulée');
      },
      error: (e) => {
        this.busy.set(null);
        this.toast.error(apiMessage(e, 'Annulation impossible'));
      },
    });
  }
}
