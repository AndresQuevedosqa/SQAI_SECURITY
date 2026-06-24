package com.sqai.strategies.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.util.Date;

@Entity
@Table(name = "strategies")
@Data
public class Strategy {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String status;
    private Integer version;
    private String createdBy;
    private String orgId;
    @Column(columnDefinition = "TEXT")
    private String inputText;
    private String systemType;
    private String stack;
    @Column(columnDefinition = "TEXT")
    private String nfrs; // JSON string
    @Column(columnDefinition = "TEXT")
    private String constraints; // JSON string
    @Column(columnDefinition = "TEXT")
    private String output;
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;
    @Temporal(TemporalType.TIMESTAMP)
    private Date updatedAt;
    @Temporal(TemporalType.TIMESTAMP)
    private Date reviewedAt;
    private String reviewedBy;
    @Column(columnDefinition = "TEXT")
    private String rejectionComment;

    private Integer coveragePct;
}
