
package com.bridgelabz.labone.repository;

import com.bridgelabz.labone.entity.CoeLab;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CoeLabRepository extends JpaRepository<CoeLab, String> {

    boolean existsByCode(String code);

    boolean existsByName(String name);
}
