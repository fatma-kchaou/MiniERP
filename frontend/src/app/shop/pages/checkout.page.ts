import { Component, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { CartService } from '../cart.service';
import { ShopApiService } from '../shop-api.service';
import { apiMessage } from '../shop.models';

/**
 * Validation de la commande : adresse de livraison + récapitulatif → POST /orders.
 * Le serveur recalcule les prix et réserve le stock ; 409 = stock insuffisant.
 */
@Component({
  selector: 'shop-checkout',
  imports: [FormsModule, RouterLink, DecimalPipe],
  template: `
    <div class="shop-container">
      <header class="editorial-head"><span>Commande · Informations</span><h1>Finaliser votre commande.</h1><p>Vérifiez vos coordonnées et votre sélection.</p></header>
      <nav class="checkout-steps" aria-label="Progression"><span class="done">1 · Panier</span><span class="active">2 · Informations</span><span>3 · Confirmation</span></nav>
      @if (!cart.lines().length) {
        <div class="empty">
          <span class="material-icons">remove_shopping_cart</span>
          <h3>Votre panier est vide</h3>
          <a class="btn" routerLink="/boutique/catalogue">Découvrir le catalogue</a>
        </div>
      } @else {
        <form class="cart" #f="ngForm" (ngSubmit)="f.valid && confirm()" novalidate>
          <div class="cart-lines checkout-form">
            <h3><span class="material-icons">local_shipping</span>Livraison</h3>
            <label>Nom complet
              <input name="fullName" [(ngModel)]="fullName" required maxlength="120" autocomplete="name" />
            </label>
            <label>Téléphone
              <input name="phone" [(ngModel)]="phone" required maxlength="30" autocomplete="tel" placeholder="+216 20 000 000" />
            </label>
            <label>Adresse de livraison
              <textarea name="address" [(ngModel)]="address" required maxlength="255" rows="3"
                        autocomplete="street-address" placeholder="Rue, ville, code postal"></textarea>
            </label>
            @if (f.submitted && f.invalid) { <p class="field-error">Merci de remplir les champs de livraison.</p> }
          </div>

          <aside class="summary">
            <h3>Récapitulatif</h3>
            @for (l of cart.lines(); track l.productId) {
              <div class="summary-line"><span>{{ l.quantity }} × {{ l.name }}</span><span>{{ l.priceTtc * l.quantity | number: '1.3-3' }}</span></div>
            }
            <div><span>Timbre fiscal</span><span>{{ cart.stampDuty() | number: '1.3-3' }} DT</span></div>
            <div class="summary-total"><span>Total TTC estimé</span><span>{{ cart.grandTotal() | number: '1.3-3' }} DT</span></div>
            <small>Le montant définitif est calculé par nos serveurs au moment de la validation.</small>
            @if (error()) { <div class="shop-alert"><span class="material-icons">error_outline</span>{{ error() }}</div> }
            <button type="submit" class="btn btn-lg btn-block" [disabled]="busy()">
              {{ busy() ? 'Validation…' : 'Confirmer la commande' }}
            </button>
            <a routerLink="/boutique/panier" class="link-btn">Modifier le panier</a>
          </aside>
        </form>
      }
    </div>
  `,
})
export class CheckoutPage {
  readonly cart = inject(CartService);
  private api = inject(ShopApiService);
  private router = inject(Router);

  fullName = inject(AuthService).getUsername();
  phone = '';
  address = '';
  busy = signal(false);
  error = signal('');

  confirm(): void {
    this.busy.set(true);
    this.error.set('');
    this.api.placeOrder({
      fullName: this.fullName.trim(),
      phone: this.phone.trim(),
      address: this.address.trim(),
      items: this.cart.lines().map((l) => ({ productId: l.productId, quantity: l.quantity })),
    }).subscribe({
      next: (order) => {
        this.cart.clear();
        this.router.navigate(['/boutique/commande/confirmation', order.id]);
      },
      error: (e) => {
        this.busy.set(false);
        if (e?.status === 409) {
          this.error.set('Stock insuffisant : ' + apiMessage(e, 'un produit n\'est plus disponible en quantité suffisante.')
            + ' Réduisez la quantité puis réessayez.');
        } else if (e?.status === 403) {
          this.error.set('Ce compte ne peut pas commander en ligne. Connectez-vous avec un compte client.');
        } else {
          this.error.set(apiMessage(e, 'La commande n\'a pas pu être enregistrée.'));
        }
      },
    });
  }
}
