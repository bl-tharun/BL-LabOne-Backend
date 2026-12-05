
package com.bridgelabz.labone.dto.response;

import java.time.LocalDateTime;

public class LocationResponse {

    private String id;
    private String code;
    private String name;
    private String kind;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public LocationResponse() {
    }

    public LocationResponse(String id, String code, String name,
                            String kind, LocalDateTime createdAt,
                            LocalDateTime updatedAt) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.kind = kind;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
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

    public String getKind() {
        return kind;
    }

    public void setKind(String kind) {
        this.kind = kind;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
