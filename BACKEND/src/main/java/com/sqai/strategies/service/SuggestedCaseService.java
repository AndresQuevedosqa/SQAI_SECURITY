package com.sqai.strategies.service;

import com.sqai.strategies.entity.SuggestedCase;
import com.sqai.strategies.repository.SuggestedCaseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Optional;

@Service
public class SuggestedCaseService {
    private final SuggestedCaseRepository repository;

    public SuggestedCaseService(SuggestedCaseRepository repository) {
        this.repository = repository;
    }

    public List<SuggestedCase> findAll() {
        return repository.findAll();
    }

    public Optional<SuggestedCase> findById(Long id) {
        return repository.findById(id);
    }

    @Transactional
    public SuggestedCase save(SuggestedCase item) {
        return repository.save(item);
    }

    @Transactional
    public void deleteById(Long id) {
        repository.deleteById(id);
    }
}
