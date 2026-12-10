
package com.bridgelabz.labone.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class LocationRequest {

    @NotBlank(message = "Location code is required")
    @Size(max = 20, message = "Location code cannot exceed 20 characters")
    private String code;

    @NotBlank(message = "Location name is required")
    @Size(max = 120, message = "Location name cannot exceed 120 characters")
    private String name;

    @Size(max = 160, message = "Location kind cannot exceed 160 characters")
    private String kind;

    public LocationRequest() {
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
}
