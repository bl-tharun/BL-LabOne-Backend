
package com.bridgelabz.labone.dto.response;

import java.util.List;

public class DesignationResponse {

    private String code;
    private String name;
    private Short rank;
    private String homeView;
    private Boolean logsTime;
    private String scopeLevel;
    private List<String> permissions;

    public DesignationResponse() {
    }

    public DesignationResponse(String code, String name, Short rank,
                               String homeView, Boolean logsTime) {
        this(code, name, rank, homeView, logsTime, null, List.of());
    }

    public DesignationResponse(String code, String name, Short rank,
                               String homeView, Boolean logsTime,
                               String scopeLevel, List<String> permissions) {
        this.code = code;
        this.name = name;
        this.rank = rank;
        this.homeView = homeView;
        this.logsTime = logsTime;
        this.scopeLevel = scopeLevel;
        this.permissions = permissions != null ? List.copyOf(permissions) : List.of();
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
        this.permissions = permissions != null ? List.copyOf(permissions) : List.of();
    }
}
