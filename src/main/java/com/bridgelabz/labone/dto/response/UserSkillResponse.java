package com.bridgelabz.labone.dto.response;

public class UserSkillResponse {

    private Short skillId;
    private String skillName;
    private Short level;

    public UserSkillResponse() {}

    public UserSkillResponse(Short skillId, String skillName, Short level) {
        this.skillId = skillId;
        this.skillName = skillName;
        this.level = level;
    }

    public Short getSkillId() { return skillId; }
    public void setSkillId(Short skillId) { this.skillId = skillId; }

    public String getSkillName() { return skillName; }
    public void setSkillName(String skillName) { this.skillName = skillName; }

    public Short getLevel() { return level; }
    public void setLevel(Short level) { this.level = level; }
}
