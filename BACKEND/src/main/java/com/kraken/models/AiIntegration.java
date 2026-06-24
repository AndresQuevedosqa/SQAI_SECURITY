package com.kraken.models;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
/**
 * Entidad que representa una integración con un proveedor de IA.
 * Esta entidad permite gestionar integraciones con proveedores de IA, facilitando la configuración de claves, modelos y tiempos de espera de manera centralizada.
 * </p>
 */

@Entity
@Table(name = "ai_integrations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiIntegration {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ai_provider_id", nullable = false)
    private AiProvider aiProvider;

    @Column(name = "api_key", nullable = false, columnDefinition = "TEXT")
    private String apiKey;

    @Column(name = "model")
    private String model;

    @Column(name = "timeout", nullable = false)
    @Builder.Default
    private int timeout = 120;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
