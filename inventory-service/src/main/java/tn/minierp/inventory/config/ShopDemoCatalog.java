package tn.minierp.inventory.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.minierp.inventory.domain.Category;
import tn.minierp.inventory.domain.Product;
import tn.minierp.inventory.repository.CategoryRepository;
import tn.minierp.inventory.repository.ProductRepository;

import java.math.BigDecimal;

/**
 * Catalogue de démonstration de la boutique : créé UNIQUEMENT si la base ne contient aucun produit.
 * Désactivable avec SHOP_DEMO_CATALOG=false.
 */
@Component
@ConditionalOnProperty(name = "SHOP_DEMO_CATALOG", havingValue = "true", matchIfMissing = true)
public class ShopDemoCatalog implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ShopDemoCatalog.class);

    private final CategoryRepository categories;
    private final ProductRepository products;

    public ShopDemoCatalog(CategoryRepository categories, ProductRepository products) {
        this.categories = categories;
        this.products = products;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (products.count() > 0) {
            return;
        }
        Category mobile = category("Téléphones", "Smartphones et accessoires");
        Category it = category("Informatique", "Ordinateurs, claviers, écrans");
        Category audio = category("Audio", "Casques, écouteurs, enceintes");
        Category watches = category("Montres", "Montres connectées et classiques");
        Category home = category("Maison", "Électroménager et décoration");
        Category beauty = category("Beauté", "Soins et cosmétiques");

        product(mobile, "TEL-A55", "Smartphone Galaxy A55 128 Go", "Écran 6,6\" AMOLED, 8 Go RAM, triple capteur 50 Mpx.", "1299.000", 25);
        product(mobile, "TEL-RN13", "Smartphone Redmi Note 13", "6,67\" 120 Hz, 256 Go, charge rapide 33 W.", "799.000", 40);
        product(mobile, "TEL-IP15", "iPhone 15 128 Go", "Puce A16 Bionic, Dynamic Island, USB-C.", "3499.000", 4);
        product(mobile, "TEL-CHG", "Chargeur rapide USB-C 65 W", "Compatible smartphones et ordinateurs portables.", "69.000", 120);
        product(it, "PC-IDEA5", "Ordinateur portable IdeaPad 5", "Core i5, 16 Go RAM, SSD 512 Go, écran 15,6\".", "2199.000", 12);
        product(it, "KB-MX", "Clavier sans fil AZERTY", "Clavier silencieux, rétroéclairé, autonomie 10 jours.", "149.000", 60);
        product(it, "MS-ERG", "Souris ergonomique", "Souris verticale Bluetooth, 6 boutons.", "89.000", 0);
        product(it, "SCR-27", "Écran 27\" QHD", "Dalle IPS 2560×1440, 75 Hz, HDMI et DisplayPort.", "899.000", 8);
        product(audio, "AUD-BUDS", "Écouteurs sans fil Buds Pro", "Réduction de bruit active, boîtier de charge.", "329.000", 35);
        product(audio, "AUD-HP", "Casque Bluetooth circum-auriculaire", "40 h d'autonomie, micro intégré.", "259.000", 18);
        product(audio, "AUD-SPK", "Enceinte portable étanche", "IP67, 12 h d'autonomie, son 360°.", "179.000", 3);
        product(watches, "WAT-FIT", "Montre connectée Fit 3", "Écran AMOLED, GPS, suivi sommeil et fréquence cardiaque.", "449.000", 22);
        product(watches, "WAT-CLS", "Montre classique acier", "Bracelet acier inoxydable, étanche 50 m.", "289.000", 10);
        product(home, "HOM-CAF", "Machine à café expresso", "15 bars, buse vapeur, réservoir 1,5 L.", "549.000", 9);
        product(home, "HOM-ASP", "Aspirateur sans fil", "Autonomie 45 min, filtre HEPA.", "699.000", 6);
        product(home, "HOM-LMP", "Lampe de bureau LED", "3 températures de couleur, port USB.", "79.000", 50);
        product(beauty, "BEA-SER", "Sérum visage vitamine C", "Flacon 30 ml, tous types de peau.", "59.000", 80);
        product(beauty, "BEA-SEC", "Sèche-cheveux ionique 2200 W", "3 températures, diffuseur inclus.", "139.000", 15);
        log.info("Catalogue de démonstration créé : {} produits", products.count());
    }

    private Category category(String name, String description) {
        Category c = new Category();
        c.setName(name);
        c.setDescription(description);
        return categories.save(c);
    }

    private void product(Category c, String sku, String name, String description, String price, int stock) {
        Product p = new Product();
        p.setSku(sku);
        p.setName(name);
        p.setDescription(description);
        BigDecimal ht = new BigDecimal(price);
        p.setPrice(ht);
        p.setCostPrice(ht.multiply(new BigDecimal("0.7")));
        p.setStockQuantity(stock);
        p.setMinStockLevel(5);
        p.setCategory(c);
        products.save(p);
    }
}
