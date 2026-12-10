package com.bridgelabz.labone.dto.request;

import jakarta.validation.constraints.*;

public class UserSkillRequest {

    @NotBlank(message = "Skill name is required")
    @Size(max = 100, message = "Skill name cannot exceed 100 characters")
    private String skillName;

    @NotNull(message = "Skill level is required")
    @Min(value = 1, message = "Skill level must be between 1 and 5")
    @Max(value = 5, message = "Skill level must be between 1 and 5")
    private Short level;

    public String getSkillName() { return skillName; }
    public void setSkillName(String skillName) { this.skillName = skillName; }

    public Short getLevel() { return level; }
    public void setLevel(Short level) { this.level = level; }
}
