
package com.bridgelabz.labone.repository;

import com.bridgelabz.labone.entity.CoeLab;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface CoeLabRepository extends JpaRepository<CoeLab, String> {

    boolean existsByCode(String code);

    boolean existsByName(String name);

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, String id);

    boolean existsByNameIgnoreCaseAndIdNot(String name, String id);

    boolean existsByLocation_Id(String locationId);

    boolean existsByHeadUserId(String userId);

    @Query(value = "SELECT COUNT(*) FROM project WHERE coe_lab_id = :coeLabId", nativeQuery = true)
    long countProjectsByCoeLabId(@Param("coeLabId") String coeLabId);

    Page<CoeLab> findByCodeContainingIgnoreCaseOrNameContainingIgnoreCase(String code, String name, Pageable pageable);
}
