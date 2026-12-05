
package com.bridgelabz.labone.dto.response;

public class DesignationResponse {

    private String code;
    private String name;
    private Short rank;
    private String homeView;
    private Boolean logsTime;

    public DesignationResponse() {
    }

    public DesignationResponse(String code, String name, Short rank,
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
