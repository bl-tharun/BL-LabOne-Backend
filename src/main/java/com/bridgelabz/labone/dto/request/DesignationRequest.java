
package com.bridgelabz.labone.dto.request;

public class DesignationRequest {

    private String code;
    private String name;
    private Short rank;
    private String homeView;
    private Boolean logsTime;

    public DesignationRequest() {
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
