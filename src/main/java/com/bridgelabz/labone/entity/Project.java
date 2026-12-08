package com.bridgelabz.labone.entity;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AccessLevel;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(
        name = "project",
        indexes = {
                @Index(name = "idx_project_coe_lab", columnList = "coe_lab_id"),
                @Index(name = "idx_project_lead", columnList = "lead_id"),
                @Index(name = "idx_project_status", columnList = "status")
        }
)
@Getter
@Setter
//@NoArgsConstructor(access = AccessLevel.PROTECTED)
@NoArgsConstructor
public class Project {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @Column(name = "name", length = 180, nullable = false, unique = true)
    private String name;

    @Column(name = "type", length = 20, nullable = false)
    private String type = "INTERNAL";

    @Column(name = "coe_lab_id", length = 36)
    private String coeLabId;

    @Column(name = "lead_id", length = 36, nullable = false)
    private String leadId;

    @Column(name = "status", length = 20, nullable = false)
    private String status = "PLANNING";

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @PrePersist
    public void generateId() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
    }
}