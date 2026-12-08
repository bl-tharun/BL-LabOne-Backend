package com.bridgelabz.labone.repository;

import com.bridgelabz.labone.entity.UserSkill;
import com.bridgelabz.labone.entity.UserSkillId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UserSkillRepository extends JpaRepository<UserSkill, UserSkillId> {

    List<UserSkill> findByUserId(String userId);

    void deleteByUserId(String userId);
}
