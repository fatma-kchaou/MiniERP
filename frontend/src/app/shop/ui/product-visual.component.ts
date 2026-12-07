import { Component, computed, input, signal } from '@angular/core';

const ICONS: [RegExp, string][] = [
  [/t[ée]l[ée]phone|mobile|smartphone/i, 'smartphone'],
  [/informatique|ordinateur|pc|clavier/i, 'laptop_mac'],
  [/audio|casque|[ée]couteur|enceinte|\bson\b/i, 'headphones'],
  [/montre|watch/i, 'watch'],
  [/maison|d[ée]co|[ée]lectrom[ée]nager/i, 'chair'],
  [/beaut[ée]|cosm[ée]tique|soin/i, 'spa'],
  [/mode|v[êe]tement|fashion/i, 'checkroom'],
  [/sport|jouet/i, 'sports_basketball'],
  [/alimentation|[ée]picerie|fruit/i, 'local_grocery_store'],
];
const TINTS = ['#e6f4fb', '#fdf3e1', '#e9f7ef', '#f3ecfb', '#fdecec', '#eaf0fb'];

/** Icône Material associée à une catégorie (utilisée aussi par les pastilles de catégories). */
export function categoryIcon(name?: string | null): string {
  return ICONS.find(([re]) => re.test(name ?? ''))?.[1] ?? 'inventory_2';
}

export function categoryTint(name?: string | null): string {
  let h = 0;
  for (const c of name ?? '') h = (h * 31 + c.charCodeAt(0)) >>> 0;
  return TINTS[h % TINTS.length];
}

/** Image du produit, ou illustration de sa catégorie quand aucune image n'est renseignée (ou qu'elle échoue). */
@Component({
  selector: 'shop-product-visual',
  template: `
    @if (imageUrl() && !failed()) {
      <img [src]="imageUrl()" [alt]="name()" loading="lazy" (error)="failed.set(true)" />
    } @else {
      <div class="pv-fallback" [style.background]="tint()" role="img" [attr.aria-label]="name()">
        <span class="material-icons">{{ icon() }}</span>
      </div>
    }
  `,
  host: { class: 'pv' },
})
export class ProductVisualComponent {
  imageUrl = input<string | undefined | null>();
  name = input<string>('');
  category = input<string | undefined | null>();
  failed = signal(false);
  icon = computed(() => categoryIcon(this.category()));
  tint = computed(() => categoryTint(this.category()));
}
