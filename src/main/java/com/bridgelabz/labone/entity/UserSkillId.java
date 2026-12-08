package com.bridgelabz.labone.entity;

import java.io.Serializable;
import java.util.Objects;

public class UserSkillId implements Serializable {

    private String userId;
    private Short skillId;

    public UserSkillId() {}

    public UserSkillId(String userId, Short skillId) {
        this.userId = userId;
        this.skillId = skillId;
    }

    public String getUserId() { return userId; }
    public Short getSkillId() { return skillId; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof UserSkillId that)) return false;
        return Objects.equals(userId, that.userId) && Objects.equals(skillId, that.skillId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, skillId);
    }
}
