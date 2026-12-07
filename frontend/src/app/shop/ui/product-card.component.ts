import { Component, inject, input } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { CartService } from '../cart.service';
import { ShopProduct } from '../shop.models';
import { ProductVisualComponent } from './product-visual.component';
import { ToastService } from '../../core/services/toast.service';

/** Carte produit : visuel, nom, prix TTC (et HT), badge de disponibilité, ajout rapide au panier. */
@Component({
  selector: 'shop-product-card',
  imports: [RouterLink, DecimalPipe, ProductVisualComponent],
  template: `
    <article class="pc" [class.pc-out]="!product().available">
      <a class="pc-media" [routerLink]="['/boutique/produit', product().id]">
        <shop-product-visual [imageUrl]="product().imageUrl" [name]="product().name" [category]="product().categoryName" />
        @if (!product().available) {
          <span class="pc-badge pc-badge-out">Rupture</span>
        } @else if (product().fewLeft) {
          <span class="pc-badge">Dernières<br />pièces</span>
        }
      </a>
      <div class="pc-body">
        <span class="pc-cat">{{ product().categoryName || 'Collection' }}</span>
        <a class="pc-name" [routerLink]="['/boutique/produit', product().id]">{{ product().name }}</a>
        <div class="pc-prices">
          <strong>{{ product().priceTtc | number: '1.3-3' }} DT</strong>
          <small>{{ product().available ? (product().fewLeft ? 'Dernières pièces' : 'Disponible') : 'Indisponible' }}</small>
        </div>
        <div class="pc-foot">
          <a class="pc-view" [routerLink]="['/boutique/produit', product().id]">Voir</a>
          <button type="button" class="pc-add" [disabled]="!product().available" (click)="add()"
                  [attr.aria-label]="'Ajouter ' + product().name + ' au panier'">
            <span class="material-icons">add</span>
          </button>
        </div>
      </div>
    </article>
  `,
})
export class ProductCardComponent {
  product = input.required<ShopProduct>();
  private cart = inject(CartService);
  private toast = inject(ToastService);

  add(): void {
    this.cart.add(this.product());
    this.toast.success(`${this.product().name} ajouté au panier`);
  }
}
