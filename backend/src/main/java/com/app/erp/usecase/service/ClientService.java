package com.app.erp.usecase.service;

import com.app.erp.adapter.repository.ClientRepository;
import com.app.erp.domain.Client;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class ClientService {

    private final ClientRepository clientRepository;

    public ClientService(ClientRepository clientRepository) {
        this.clientRepository = clientRepository;
    }

    public List<Client> getAllClients() {
        return clientRepository.findAll();
    }

    public Optional<Client> getClientById(Long id) {
        return clientRepository.findById(id);
    }

    public Client createClient(Client client) {
        if (client.getName() == null || client.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Client name is required");
        }
        return clientRepository.save(client);
    }

    public Client updateClient(Long id, Client clientDetails) {
        Client client = clientRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Client not found with id: " + id));

        if (clientDetails.getName() != null) {
            client.setName(clientDetails.getName());
        }
        if (clientDetails.getEmail() != null) {
            client.setEmail(clientDetails.getEmail());
        }
        if (clientDetails.getPhone() != null) {
            client.setPhone(clientDetails.getPhone());
        }
        if (clientDetails.getAddress() != null) {
            client.setAddress(clientDetails.getAddress());
        }
        if (clientDetails.getFiscalNumber() != null) {
            client.setFiscalNumber(clientDetails.getFiscalNumber());
        }

        return clientRepository.save(client);
    }

    public void deleteClient(Long id) {
        if (!clientRepository.existsById(id)) {
            throw new RuntimeException("Client not found with id: " + id);
        }
        clientRepository.deleteById(id);
    }

    public long countClients() {
        return clientRepository.count();
    }
}
