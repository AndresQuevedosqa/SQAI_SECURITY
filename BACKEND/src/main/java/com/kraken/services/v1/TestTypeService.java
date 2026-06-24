
package com.kraken.services.v1;

import com.kraken.dto.requests.v1.TestTypeRequestDTO;
import com.kraken.dto.responses.v1.TestTypeResponseDTO;
import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.TestType;
import com.kraken.repositories.TestTypeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TestTypeService implements TestTypeServiceInterface {

    private final TestTypeRepository repository;

    // Métodos para compatibilidad con testAutomationId (String)
    @Override
    @Transactional(readOnly = true)
    public TestTypeResponseDTO getByTestAutomationId(String testAutomationId) {
        TestType entity = repository.findBySlug(testAutomationId)
                .orElseThrow(() -> new ResourceNotFoundException("Test Type not found by testAutomationId"));
        return map(entity);
    }

    @Override
    @Transactional
    public TestTypeResponseDTO updateByTestAutomationId(String testAutomationId, TestTypeRequestDTO request) {
        TestType entity = repository.findBySlug(testAutomationId)
                .orElseThrow(() -> new ResourceNotFoundException("Test Type not found by testAutomationId"));
        if (request.slug() != null) entity.setSlug(request.slug());
        if (request.name() != null) entity.setName(request.name());
        if (request.description() != null) entity.setDescription(request.description());
        return map(repository.save(entity));
    }

    @Override
    @Transactional
    public void deleteByTestAutomationId(String testAutomationId) {
        TestType entity = repository.findBySlug(testAutomationId)
                .orElseThrow(() -> new ResourceNotFoundException("Test Type not found by testAutomationId"));
        repository.deleteById(entity.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TestTypeResponseDTO> getAll() {
        return repository.findAll().stream()
                .map(this::map)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public TestTypeResponseDTO getById(Long id) {
        TestType entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Test Type not found"));
        return map(entity);
    }

    @Override
    @Transactional
    public TestTypeResponseDTO create(TestTypeRequestDTO request) {
        TestType entity = TestType.builder()
                .slug(request.slug())
                .name(request.name())
                .description(request.description())
                .build();
        return map(repository.save(entity));
    }

    @Override
    @Transactional
    public TestTypeResponseDTO update(Long id, TestTypeRequestDTO request) {
        TestType entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Test Type not found"));
        if (request.slug() != null) entity.setSlug(request.slug());
        if (request.name() != null) entity.setName(request.name());
        if (request.description() != null) entity.setDescription(request.description());
        return map(repository.save(entity));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new ResourceNotFoundException("Test Type not found");
        }
        repository.deleteById(id);
    }

    private TestTypeResponseDTO map(TestType e) {
        return new TestTypeResponseDTO(
                e.getId(),
                e.getSlug(),
                e.getName(),
                e.getDescription(),
                e.getCreatedAt(),
                e.getUpdatedAt()
        );
    }
}
