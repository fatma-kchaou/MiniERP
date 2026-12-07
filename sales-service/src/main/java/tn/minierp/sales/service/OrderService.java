package tn.minierp.sales.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.minierp.sales.domain.Client;
import tn.minierp.sales.domain.Sale;
import tn.minierp.sales.domain.SaleChannel;
import tn.minierp.sales.domain.SaleStatus;
import tn.minierp.sales.dto.OrderDtos.*;
import tn.minierp.sales.dto.SalesDtos.SaleItemRequest;
import tn.minierp.sales.exception.BusinessException;
import tn.minierp.sales.exception.ResourceNotFoundException;
import tn.minierp.sales.repository.ClientRepository;
import tn.minierp.sales.repository.SaleRepository;

import java.util.List;

/**
 * Commandes de la boutique en ligne. Une commande est une vente de canal ONLINE :
 * stock réservé (gRPC ReserveStock), statistiques (gRPC RecordSale) et déclaration fiscale (SOAP)
 * exactement comme une vente caisse. Chaque client ne voit que ses propres commandes.
 */
@Service
@Transactional
public class OrderService {

    private final SaleService sales;
    private final SaleRepository saleRepository;
    private final ClientRepository clients;

    public OrderService(SaleService sales, SaleRepository saleRepository, ClientRepository clients) {
        this.sales = sales;
        this.saleRepository = saleRepository;
        this.clients = clients;
    }

    public OrderResponse place(OrderRequest req, String customerEmail) {
        String email = requireCustomer(customerEmail);
        Client client = clients.findFirstByEmailIgnoreCaseOrderByIdAsc(email).orElseGet(Client::new);
        client.setEmail(email);
        client.setName(req.fullName().trim());
        client.setPhone(req.phone().trim());
        client.setAddress(req.address().trim());
        client = clients.save(client);

        List<SaleItemRequest> items = req.items().stream()
                .map(l -> new SaleItemRequest(l.productId(), null, l.quantity(), null)).toList();
        try {
            return toResponse(sales.recordOnline(client.getId(), items, email));
        } catch (BusinessException e) {
            if (e.getStatus() == HttpStatus.CONFLICT && e.getMessage() != null) {
                // Le client ne doit pas connaître le stock exact : on retire « disponible X, demandé Y »
                throw new BusinessException(HttpStatus.CONFLICT,
                        e.getMessage().replaceAll("\\s*:\\s*disponible.*$", "") + " : quantité demandée indisponible");
            }
            throw e;
        }
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> mine(String customerEmail) {
        return saleRepository.findByCustomerEmailIgnoreCaseOrderBySaleDateDesc(requireCustomer(customerEmail))
                .stream().map(OrderService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse get(Long id, String customerEmail) {
        return toResponse(owned(id, customerEmail));
    }

    /** Annulation par le client : le stock réservé est rendu (gRPC AddStock). */
    public OrderResponse cancel(Long id, String customerEmail) {
        Sale s = owned(id, customerEmail);
        if (s.getStatus() == SaleStatus.ANNULEE) {
            throw new BusinessException(HttpStatus.CONFLICT, "Cette commande est déjà annulée");
        }
        return toResponse(sales.cancel(s));
    }

    /** 404 (et non 403) si la commande appartient à un autre client : on ne révèle pas qu'elle existe. */
    private Sale owned(Long id, String customerEmail) {
        String email = requireCustomer(customerEmail);
        return saleRepository.findWithItemsById(id)
                .filter(s -> s.getChannel() == SaleChannel.ONLINE && email.equalsIgnoreCase(s.getCustomerEmail()))
                .orElseThrow(() -> new ResourceNotFoundException("Commande", id));
    }

    private static String requireCustomer(String email) {
        if (email == null || email.isBlank()) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "Connexion client requise");
        }
        return email.trim();
    }

    static OrderResponse toResponse(Sale s) {
        Client c = s.getClient();
        return new OrderResponse(s.getId(), s.getInvoiceNumber(), s.getSaleDate(),
                s.getStatus() == SaleStatus.ANNULEE ? "ANNULEE" : "CONFIRMEE",
                s.getTotalHt(), s.getTotalTva(), s.getStampDuty(), s.getTotalTtc(),
                s.getItems().stream().map(i -> new OrderLine(i.getProductId(), i.getProductName(), i.getQuantity(),
                        i.getUnitPrice(), i.getLineHt())).toList(),
                c.getName(), c.getPhone(), c.getAddress(), s.getFiscalStatus(), s.getDeclarationNumber());
    }
}
