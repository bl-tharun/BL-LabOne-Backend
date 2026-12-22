package com.bridgelabz.labone.repository;

import com.bridgelabz.labone.entity.ProjectMember;
import com.bridgelabz.labone.entity.ProjectMemberId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface ProjectMemberRepository extends JpaRepository<ProjectMember, ProjectMemberId> {

    List<ProjectMember> findByProjectIdIn(Collection<String> projectIds);

    boolean existsByProjectIdAndUserIdIn(String projectId, Collection<String> userIds);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM ProjectMember m WHERE m.projectId = :projectId")
    void deleteByProjectId(@Param("projectId") String projectId);
}
