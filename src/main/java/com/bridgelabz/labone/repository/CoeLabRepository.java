
package com.bridgelabz.labone.repository;

import com.bridgelabz.labone.entity.CoeLab;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CoeLabRepository extends JpaRepository<CoeLab, String> {

    boolean existsByCode(String code);

    boolean existsByName(String name);
    boolean existsByLocation_Id(String locationId);
    
    Page<CoeLab> findByCodeContainingIgnoreCaseOrNameContainingIgnoreCase(
            String code,
            String name,
            Pageable pageable
    );
}
