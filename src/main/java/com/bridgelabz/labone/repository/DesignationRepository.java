
package com.bridgelabz.labone.repository;

import com.bridgelabz.labone.entity.Designation;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface DesignationRepository
        extends JpaRepository<Designation, String> {

    boolean existsByName(String name);

    Page<Designation> findByCodeContainingIgnoreCaseOrNameContainingIgnoreCase(
            String code,
            String name,
            Pageable pageable
    );
}
