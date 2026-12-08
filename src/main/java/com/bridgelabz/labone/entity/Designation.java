
package com.bridgelabz.labone.entity;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "designation")
@Getter
@Setter
@NoArgsConstructor
public class Designation {

    @Id
    @Column(name = "code", length = 40, nullable = false)
    private String code;

    @Column(name = "name", length = 120, nullable = false, unique = true)
    private String name;

    // nrank is used because RANK is a reserved word in MySQL.
    @Column(name = "nrank", nullable = false)
    private Short rank;

    @Column(name = "home_view", length = 80, nullable = false)
    private String homeView;

    @Column(name = "logs_time", nullable = false)
    private Boolean logsTime;

    public Designation(String code, String name, Short rank,
                       String homeView, Boolean logsTime) {
        this.code = code;
        this.name = name;
        this.rank = rank;
        this.homeView = homeView;
        this.logsTime = logsTime;
    }
}
