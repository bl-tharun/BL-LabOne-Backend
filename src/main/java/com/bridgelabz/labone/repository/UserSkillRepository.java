package com.bridgelabz.labone.repository;

import com.bridgelabz.labone.entity.UserSkill;
import com.bridgelabz.labone.entity.UserSkillId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UserSkillRepository extends JpaRepository<UserSkill, UserSkillId> {

    List<UserSkill> findByUserId(String userId);

    List<UserSkill> findByUserIdIn(List<String> userIds);

    boolean existsByVerifiedBy(String userId);

    @Modifying(clearAutomatically = true)
    @Query(value = "DELETE FROM user_skill WHERE user_id = :userId", nativeQuery = true)
    void deleteByUserId(@Param("userId") String userId);
}
