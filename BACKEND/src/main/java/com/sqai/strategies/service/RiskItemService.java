package com.sqai.strategies.service;

import com.sqai.strategies.entity.RiskItem;
import com.sqai.strategies.repository.RiskItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Optional;

@Service
public class RiskItemService {
    private final RiskItemRepository repository;

    public RiskItemService(RiskItemRepository repository) {
        this.repository = repository;
    }

    public List<RiskItem> findAll() {
        return repository.findAll();
    }

    public Optional<RiskItem> findById(Long id) {
        return repository.findById(id);
    }

    @Transactional
    public RiskItem save(RiskItem item) {
        return repository.save(item);
    }

    @Transactional
    public void deleteById(Long id) {
        repository.deleteById(id);
    }
}
