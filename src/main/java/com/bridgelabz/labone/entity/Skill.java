package com.bridgelabz.labone.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "skill")
public class Skill {

    // Assigned by the app (SkillRepository.insert), not by AUTO_INCREMENT: TiDB hands out ids in large batches
    // and its counter ran past what the SMALLINT UNSIGNED column holds, so every new skill failed.
    @Id
    @Column(name = "id")
    private Short id;

    @Column(name = "name", length = 100, nullable = false, unique = true)
    private String name;

    public Skill() {}

    public Skill(String name) {
        this.name = name;
    }

    public Short getId() { return id; }
    public void setId(Short id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
}
