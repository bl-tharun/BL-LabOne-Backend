package com.bridgelabz.labone.repository;

import com.bridgelabz.labone.entity.Project;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Optional;

@Repository
public interface ProjectRepository extends JpaRepository<Project, String> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, String id);

    /** Serialises changes to one project and its members, e.g. removing a member while they become the lead. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Project p WHERE p.id = :id")
    Optional<Project> findByIdForUpdate(@Param("id") String id);

    /**
     * Projects the caller can see: all of them, or those in {@code scopeCoeLabId}, or with a lead or member in
     * {@code visibleUserIds}. {@code q} matches the project, CoE lab, lead or a member by name.
     */
    @Query("""
            SELECT p FROM Project p
            WHERE (:q IS NULL
                   OR LOWER(p.name) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR EXISTS (SELECT 1 FROM CoeLab c
                               WHERE c.id = p.coeLabId AND LOWER(c.name) LIKE LOWER(CONCAT('%', :q, '%')))
                   OR EXISTS (SELECT 1 FROM AppUser l
                               WHERE l.id = p.leadId AND LOWER(l.fullName) LIKE LOWER(CONCAT('%', :q, '%')))
                   OR EXISTS (SELECT 1 FROM ProjectMember m JOIN AppUser u ON u.id = m.userId
                               WHERE m.projectId = p.id AND LOWER(u.fullName) LIKE LOWER(CONCAT('%', :q, '%'))))
            AND (:coeLabId IS NULL OR p.coeLabId = :coeLabId)
            AND (:status IS NULL OR p.status = :status)
            AND (:allProjects = true
                 OR p.coeLabId = :scopeCoeLabId
                 OR p.leadId IN :visibleUserIds
                 OR EXISTS (SELECT 1 FROM ProjectMember v
                             WHERE v.projectId = p.id AND v.userId IN :visibleUserIds))
            """)
    Page<Project> findWithFilters(
            @Param("q") String q,
            @Param("coeLabId") String coeLabId,
            @Param("status") String status,
            @Param("allProjects") boolean allProjects,
            @Param("scopeCoeLabId") String scopeCoeLabId,
            @Param("visibleUserIds") Collection<String> visibleUserIds,
            Pageable pageable);
}
