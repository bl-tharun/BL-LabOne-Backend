
package com.bridgelabz.labone.repository;

import com.bridgelabz.labone.entity.Location;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface LocationRepository extends JpaRepository<Location, String> {

    boolean existsByCode(String code);

    boolean existsByName(String name);
}
