
package com.bridgelabz.labone.dto.request;

public class CoeLabRequest {

    private String code;
    private String name;
    private String university;
    private String locationId;
    private String headUserId;

    public CoeLabRequest() {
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

    public String getUniversity() {
        return university;
    }

    public void setUniversity(String university) {
        this.university = university;
    }

    public String getLocationId() {
        return locationId;
    }

    public void setLocationId(String locationId) {
        this.locationId = locationId;
    }

    public String getHeadUserId() {
        return headUserId;
    }

    public void setHeadUserId(String headUserId) {
        this.headUserId = headUserId;
    }
}
