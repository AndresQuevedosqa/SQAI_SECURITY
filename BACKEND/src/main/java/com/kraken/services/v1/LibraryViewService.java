package com.kraken.services.v1;

import com.kraken.dto.requests.v1.LibraryViewRequestDTO;
import com.kraken.dto.responses.v1.LibraryViewResponseDTO;
import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.LibraryApplication;
import com.kraken.models.LibraryView;
import com.kraken.models.User;
import com.kraken.repositories.LibraryApplicationRepository;
import com.kraken.repositories.LibraryViewRepository;
import com.kraken.utilities.SecurityUtils;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
/**
 * Servicio para la gestión de vistas de librería. Implementa la interfaz y proporciona operaciones
 * de negocio sobre las vistas de librería, incluyendo creación, actualización, consulta y eliminación.
 */

@Service
@RequiredArgsConstructor
public class LibraryViewService implements LibraryViewServiceInterface {
    private final LibraryViewRepository libraryViewRepository;
    private final LibraryApplicationRepository libraryApplicationRepository;
    private final SecurityUtils securityUtils;
    
    @Override
    @Transactional
    public LibraryViewResponseDTO createView(LibraryViewRequestDTO viewDTO) {
        LibraryApplication application = libraryApplicationRepository.findById(viewDTO.libraryApplicationId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Library Application not found with ID: " + viewDTO.libraryApplicationId()));

        LibraryView view = LibraryView.builder()
                .name(viewDTO.name())
                .libraryApplication(application)
                .build();

        LibraryView savedView = libraryViewRepository.save(view);
        return mapToDTO(savedView);
    }

    @Override
    public LibraryViewResponseDTO getViewById(String id) {
        LibraryView view = libraryViewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("View not found with ID: " + id));
        return mapToDTO(view);
    }

    @Override
    public List<LibraryViewResponseDTO> getAllViews() {
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String applicationId = currentUser.getProfile().getApplication().getId();

        List<LibraryView> views = libraryViewRepository.findByLibraryApplicationId(applicationId);

        return views.stream()
            .map(view -> {
                LibraryViewResponseDTO dto = LibraryViewResponseDTO.fromEntity(view);
                
                return dto;
            })
            .toList();
    }

    @Override
    @Transactional
    public LibraryViewResponseDTO updateView(String id, LibraryViewRequestDTO viewDTO) {
        LibraryView view = libraryViewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("View not found with ID: " + id));

        if (!view.getLibraryApplication().getId().equals(viewDTO.libraryApplicationId())) {
            LibraryApplication application = libraryApplicationRepository.findById(viewDTO.libraryApplicationId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Library Application not found with ID: " + viewDTO.libraryApplicationId()));
            view.setLibraryApplication(application);
        }

        view.setName(viewDTO.name());
        LibraryView updatedView = libraryViewRepository.save(view);
        return mapToDTO(updatedView);
    }

    @Override
    @Transactional
    public void deleteView(String id) {
        LibraryView view = libraryViewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("View not found with ID: " + id));
        libraryViewRepository.delete(view);
    }

    private LibraryViewResponseDTO mapToDTO(LibraryView view) {
        return new LibraryViewResponseDTO(
                view.getId()
                ,view.getName()
                ,view.getLibraryApplication().getId()
                // view.getCreatedAt(),
                // view.getUpdatedAt(),
                // view.isActive()
        );
    }
}