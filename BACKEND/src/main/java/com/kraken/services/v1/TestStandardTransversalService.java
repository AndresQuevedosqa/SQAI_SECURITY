
package com.kraken.services.v1;

import com.kraken.dto.requests.v1.TestStandardTransversalRequestDTO;
import com.kraken.dto.responses.v1.TestStandardTransversalResponseDTO;
import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.TestStandardTransversal;
import com.kraken.repositories.TestStandardTransversalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TestStandardTransversalService implements TestStandardTransversalServiceInterface {

    private final TestStandardTransversalRepository repository;

    // Métodos para compatibilidad con testAutomationId (String)
    @Override
    @Transactional(readOnly = true)
    public TestStandardTransversalResponseDTO getByTestAutomationId(String testAutomationId) {
        TestStandardTransversal entity = repository.findBySlug(testAutomationId)
                .orElseThrow(() -> new ResourceNotFoundException("Test Standard Transversal not found by testAutomationId"));
        return map(entity);
    }

    @Override
    @Transactional
    public TestStandardTransversalResponseDTO updateByTestAutomationId(String testAutomationId, TestStandardTransversalRequestDTO request) {
        TestStandardTransversal entity = repository.findBySlug(testAutomationId)
                .orElseThrow(() -> new ResourceNotFoundException("Test Standard Transversal not found by testAutomationId"));
        if (request.slug() != null) {
            if (repository.existsBySlugAndIdNot(request.slug(), entity.getId())) {
                throw new com.kraken.exceptions.DuplicateResourceException("Test Standard Transversal slug already exists");
            }
            entity.setSlug(request.slug());
        }
        if (request.name() != null) {
            if (repository.existsByNameAndIdNot(request.name(), entity.getId())) {
                throw new com.kraken.exceptions.DuplicateResourceException("Test Standard Transversal name already exists");
            }
            entity.setName(request.name());
        }
        if (request.description() != null) entity.setDescription(request.description());
        if (request.isActive() != null) entity.setActive(request.isActive());
        return map(repository.save(entity));
    }

    @Override
    @Transactional
    public void deleteByTestAutomationId(String testAutomationId) {
        TestStandardTransversal entity = repository.findBySlug(testAutomationId)
                .orElseThrow(() -> new ResourceNotFoundException("Test Standard Transversal not found by testAutomationId"));
        repository.deleteById(entity.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TestStandardTransversalResponseDTO> getAll() {
        return repository.findAll().stream()
                .map(this::map)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public TestStandardTransversalResponseDTO getById(Long id) {
        TestStandardTransversal entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Test Standard Transversal not found"));
        return map(entity);
    }

    @Override
    @Transactional
    public TestStandardTransversalResponseDTO create(TestStandardTransversalRequestDTO request) {
        if (repository.existsBySlug(request.slug())) {
            throw new com.kraken.exceptions.DuplicateResourceException("Test Standard Transversal slug already exists");
        }
        if (repository.existsByName(request.name())) {
            throw new com.kraken.exceptions.DuplicateResourceException("Test Standard Transversal name already exists");
        }
        TestStandardTransversal entity = TestStandardTransversal.builder()
                .slug(request.slug())
                .name(request.name())
                .description(request.description())
                .isActive(request.isActive() == null ? true : request.isActive())
                .build();
        return map(repository.save(entity));
    }

    @Override
    @Transactional
    public TestStandardTransversalResponseDTO update(Long id, TestStandardTransversalRequestDTO request) {
        TestStandardTransversal entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Test Standard Transversal not found"));
        if (request.slug() != null) {
            if (repository.existsBySlugAndIdNot(request.slug(), id)) {
                throw new com.kraken.exceptions.DuplicateResourceException("Test Standard Transversal slug already exists");
            }
            entity.setSlug(request.slug());
        }
        if (request.name() != null) {
            if (repository.existsByNameAndIdNot(request.name(), id)) {
                throw new com.kraken.exceptions.DuplicateResourceException("Test Standard Transversal name already exists");
            }
            entity.setName(request.name());
        }
        if (request.description() != null) entity.setDescription(request.description());
        if (request.isActive() != null) entity.setActive(request.isActive());
        return map(repository.save(entity));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new ResourceNotFoundException("Test Standard Transversal not found");
        }
        repository.deleteById(id);
    }

    private TestStandardTransversalResponseDTO map(TestStandardTransversal e) {
        return new TestStandardTransversalResponseDTO(
                e.getId(),
                e.getSlug(),
                e.getName(),
                e.getDescription(),
                e.isActive(),
                e.getCreatedAt(),
                e.getUpdatedAt()
        );
    }
}
