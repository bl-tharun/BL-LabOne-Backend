
package com.bridgelabz.labone.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Locale;

@Entity
@Table(name = "designation")
public class Designation {

    @Id
    @NotBlank(message = "Designation code is required")
    @Size(max = 40, message = "Designation code cannot exceed 40 characters")
    @Column(name = "code", length = 40, nullable = false)
    private String code;

    @NotBlank(message = "Designation name is required")
    @Size(max = 120, message = "Designation name cannot exceed 120 characters")
    @Column(name = "name", length = 120, nullable = false, unique = true)
    private String name;

    // the column is nrank because RANK is a reserved word in MySQL 8
    @NotNull(message = "Designation rank is required")
    @Min(value = 1, message = "Designation rank must be at least 1")
    @Max(value = 100, message = "Designation rank cannot exceed 100")
    @Column(name = "nrank", nullable = false)
    private Short rank;

    @NotBlank(message = "Home view is required")
    @Size(max = 80, message = "Home view cannot exceed 80 characters")
    @Pattern(
            regexp = "^(executive-overview|operations|coe-labs|lab-overview|team-overview|my-day|my_day|dashboard)$",
            message = "Invalid home view"
    )
    @Column(name = "home_view", length = 80, nullable = false)
    private String homeView;

    @NotNull(message = "logsTime is required")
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

    @Transient
    @NotNull(message = "requiresManager is required")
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
