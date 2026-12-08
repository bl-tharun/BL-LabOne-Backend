package com.bridgelabz.labone.repository;

import com.bridgelabz.labone.entity.Project;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ProjectRepository extends JpaRepository<Project, String> {

    boolean existsByName(String name);

    boolean existsByNameAndIdNot(String name, String id);

    // Used to prevent deleting a CoE Lab that is assigned to a project
    boolean existsByCoeLabId(String coeLabId);
}