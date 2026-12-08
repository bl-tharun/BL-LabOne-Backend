package com.bridgelabz.labone.repository;

import com.bridgelabz.labone.entity.Skill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SkillRepository extends JpaRepository<Skill, Short> {

    Optional<Skill> findByNameIgnoreCase(String name);

    // shortcut: MAX+1 lets two requests creating new skills at the same moment collide (one gets 409 and retries);
    // use a sequence if skill creation ever becomes frequent.
    @Query(value = "SELECT COALESCE(MAX(id), 0) + 1 FROM skill", nativeQuery = true)
    int nextId();

    // Insert only: save() with an assigned id would merge, and could rename the row that already has that id.
    @Modifying
    @Query(value = "INSERT INTO skill (id, name) VALUES (:id, :name)", nativeQuery = true)
    void insert(@Param("id") short id, @Param("name") String name);
}
