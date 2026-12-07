import { Component, inject } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { CartService } from '../cart.service';
import { ProductVisualComponent } from '../ui/product-visual.component';

/** Panier : modifier les quantités, retirer un produit, total TTC estimé, passer commande. */
@Component({
  selector: 'shop-cart',
  imports: [RouterLink, DecimalPipe, ProductVisualComponent],
  template: `
    <div class="shop-container">
      <header class="editorial-head"><span>Votre sélection</span><h1>Votre panier.</h1><p>Vérifiez les articles et les quantités avant de poursuivre.</p></header>
      @if (cart.lines().length) {
        <div class="cart">
          <div class="cart-lines">
            @for (l of cart.lines(); track l.productId) {
              <div class="cart-line">
                <a class="cart-media" [routerLink]="['/boutique/produit', l.productId]">
                  <shop-product-visual [imageUrl]="l.imageUrl" [name]="l.name" [category]="l.categoryName" />
                </a>
                <div class="cart-info">
                  <a [routerLink]="['/boutique/produit', l.productId]">{{ l.name }}</a>
                  <small>{{ l.priceTtc | number: '1.3-3' }} DT TTC l'unité</small>
                </div>
                <div class="qty">
                  <button type="button" (click)="cart.setQuantity(l.productId, l.quantity - 1)" aria-label="Moins">−</button>
                  <span>{{ l.quantity }}</span>
                  <button type="button" (click)="cart.setQuantity(l.productId, l.quantity + 1)" aria-label="Plus">+</button>
                </div>
                <strong class="cart-sub">{{ l.priceTtc * l.quantity | number: '1.3-3' }} DT</strong>
                <button type="button" class="icon-btn" (click)="cart.remove(l.productId)" aria-label="Retirer">
                  <span class="material-icons">delete_outline</span></button>
              </div>
            }
            <button type="button" class="link-btn" (click)="cart.clear()">Vider le panier</button>
          </div>
          <aside class="summary">
            <h3>Récapitulatif</h3>
            <div><span>Articles ({{ cart.count() }})</span><span>{{ cart.totalTtc() | number: '1.3-3' }} DT</span></div>
            <div><span>Timbre fiscal</span><span>{{ cart.stampDuty() | number: '1.3-3' }} DT</span></div>
            <div class="summary-total"><span>Total TTC</span><span>{{ cart.grandTotal() | number: '1.3-3' }} DT</span></div>
            <button type="button" class="btn btn-lg btn-block" (click)="checkout()">Passer la commande</button>
            <a routerLink="/boutique/catalogue" class="link-btn">Continuer mes achats</a>
          </aside>
        </div>
      } @else {
        <div class="empty">
          <span class="material-icons">remove_shopping_cart</span>
          <h3>Votre panier est vide</h3>
          <p>Parcourez le catalogue et ajoutez vos produits préférés.</p>
          <a class="btn" routerLink="/boutique/catalogue">Découvrir le catalogue</a>
        </div>
      }
    </div>
  `,
})
export class CartPage {
  readonly cart = inject(CartService);
  private router = inject(Router);

  checkout(): void {
    this.router.navigate(['/boutique/commande']);
  }
}
