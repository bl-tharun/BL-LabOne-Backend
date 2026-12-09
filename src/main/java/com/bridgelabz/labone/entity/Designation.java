
package com.bridgelabz.labone.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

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

    @Column(name = "scope_level", length = 40, nullable = false)
    private String scopeLevel = "OWN";

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "permissions", columnDefinition = "json", nullable = false)
    private List<String> permissions = new ArrayList<>();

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

    public Designation(String code, String name, Short rank, String homeView, Boolean logsTime, String scopeLevel, List<String> permissions) {
        this.code = code;
        this.name = name;
        this.rank = rank;
        this.homeView = homeView;
        this.logsTime = logsTime;
        this.scopeLevel = scopeLevel;
        this.permissions = permissions;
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
    public String getScopeLevel() {
        return scopeLevel;
    }

    public void setScopeLevel(String scopeLevel) {
        this.scopeLevel = scopeLevel;
    }

    public List<String> getPermissions() {
        return permissions;
    }

    public void setPermissions(List<String> permissions) {
        this.permissions = permissions != null ? permissions : new ArrayList<>();
    }

    @Transient
    public Boolean getRequiresManager() {
        if (code == null) {
            return Boolean.TRUE;
        }
        return switch (code.toUpperCase(Locale.ROOT)) {
            case "CEO", "COO", "CTO" -> Boolean.FALSE;
            default -> Boolean.TRUE;
        };
    }
}
