
package com.bridgelabz.labone.repository;

import com.bridgelabz.labone.entity.AppUser;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AppUserRepository extends JpaRepository<AppUser, String> {

    boolean existsByEmail(String email);

    boolean existsByEmailAndIdNot(String email, String id);
}
