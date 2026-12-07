
package com.bridgelabz.labone.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "designation")
public class Designation {

    @Id
    @Column(name = "code", length = 40, nullable = false)
    private String code;

    @Column(name = "name", length = 120, nullable = false, unique = true)
    private String name;

    // the column is nrank because RANK is a reserved word in MySQL 8
    @Column(name = "nrank", nullable = false)
    private Short rank;

    @Column(name = "home_view", length = 80, nullable = false)
    private String homeView;

    @Column(name = "logs_time", nullable = false)
    private Boolean logsTime;

    public Designation() {
    }

    public Designation(String code, String name, Short rank,
                       String homeView, Boolean logsTime) {
        this.code = code;
        this.name = name;
        this.rank = rank;
        this.homeView = homeView;
        this.logsTime = logsTime;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Short getRank() {
        return rank;
    }

    public void setRank(Short rank) {
        this.rank = rank;
    }

    public String getHomeView() {
        return homeView;
    }

    public void setHomeView(String homeView) {
        this.homeView = homeView;
    }

    public Boolean getLogsTime() {
        return logsTime;
    }

    public void setLogsTime(Boolean logsTime) {
        this.logsTime = logsTime;
    }
}
