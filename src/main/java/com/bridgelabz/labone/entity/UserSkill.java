package com.bridgelabz.labone.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "user_skill")
@IdClass(UserSkillId.class)
public class UserSkill {

    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "user_id", length = 36, nullable = false)
    private String userId;

    @Id
    @Column(name = "skill_id", nullable = false)
    private Short skillId;

    @Column(name = "level", nullable = false)
    private Short level;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "verified_by", length = 36)
    private String verifiedBy;

    public UserSkill() {}

    public UserSkill(String userId, Short skillId, Short level) {
        this.userId = userId;
        this.skillId = skillId;
        this.level = level;
    }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public Short getSkillId() { return skillId; }
    public void setSkillId(Short skillId) { this.skillId = skillId; }

    public Short getLevel() { return level; }
    public void setLevel(Short level) { this.level = level; }

    public String getVerifiedBy() { return verifiedBy; }
    public void setVerifiedBy(String verifiedBy) { this.verifiedBy = verifiedBy; }
}
