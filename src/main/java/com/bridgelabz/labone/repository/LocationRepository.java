
package com.bridgelabz.labone.repository;

import com.bridgelabz.labone.entity.Location;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface LocationRepository extends JpaRepository<Location, String> {

    boolean existsByCode(String code);

    boolean existsByName(String name);

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, String id);

    boolean existsByNameIgnoreCaseAndIdNot(String name, String id);

    @Query(value = "SELECT COUNT(*) FROM project p JOIN coe_lab c ON p.coe_lab_id = c.id WHERE c.location_id = :locationId",
            nativeQuery = true)
    long countProjectsByLocationId(@Param("locationId") String locationId);

    Page<Location> findByCodeContainingIgnoreCaseOrNameContainingIgnoreCase(String code, String name, Pageable pageable);
}
