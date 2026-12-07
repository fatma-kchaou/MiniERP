package tn.minierp.sales.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.minierp.sales.domain.Client;
import tn.minierp.sales.dto.SalesDtos.ClientRequest;
import tn.minierp.sales.dto.SalesDtos.ClientResponse;
import tn.minierp.sales.exception.BusinessException;
import tn.minierp.sales.exception.ResourceNotFoundException;
import tn.minierp.sales.repository.ClientRepository;
import tn.minierp.sales.repository.SaleRepository;

import java.util.List;

@Service
@Transactional
public class ClientService {

    private final ClientRepository clients;
    private final SaleRepository sales;

    public ClientService(ClientRepository clients, SaleRepository sales) {
        this.clients = clients;
        this.sales = sales;
    }

    @Transactional(readOnly = true)
    public List<ClientResponse> list(String search) {
        List<Client> list = (search == null || search.isBlank())
                ? clients.findAll()
                : clients.findByNameContainingIgnoreCaseOrderByName(search);
        return list.stream().map(ClientService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ClientResponse get(Long id) {
        return toResponse(find(id));
    }

    public ClientResponse create(ClientRequest req) {
        if (req.email() != null && clients.existsByEmailIgnoreCase(req.email())) {
            throw new BusinessException(HttpStatus.CONFLICT, "Un client avec cet e-mail existe déjà");
        }
        Client c = new Client();
        apply(c, req);
        return toResponse(clients.save(c));
    }

    public ClientResponse update(Long id, ClientRequest req) {
        Client c = find(id);
        apply(c, req);
        return toResponse(c);
    }

    public void delete(Long id) {
        Client c = find(id);
        if (sales.existsByClientId(id)) {
            throw new BusinessException(HttpStatus.CONFLICT, "Impossible de supprimer un client qui a des ventes");
        }
        clients.delete(c);
    }

    Client find(Long id) {
        return clients.findById(id).orElseThrow(() -> new ResourceNotFoundException("Client", id));
    }

    private static void apply(Client c, ClientRequest r) {
        c.setName(r.name());
        c.setEmail(r.email());
        c.setPhone(r.phone());
        c.setAddress(r.address());
        c.setFiscalNumber(r.fiscalNumber());
    }

    static ClientResponse toResponse(Client c) {
        return new ClientResponse(c.getId(), c.getName(), c.getEmail(), c.getPhone(), c.getAddress(), c.getFiscalNumber());
    }
}
