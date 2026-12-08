
package com.bridgelabz.labone.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
public class DesignationRequest {

    @NotBlank(message = "Designation code is required")
    @Size(max = 40, message = "Designation code cannot exceed 40 characters")
    private String code;

    @NotBlank(message = "Designation name is required")
    @Size(max = 120, message = "Designation name cannot exceed 120 characters")
    private String name;

    @NotNull(message = "Designation rank is required")
    @Positive(message = "Designation rank must be greater than zero")
    private Short rank;

    @NotBlank(message = "Home view is required")
    @Size(max = 80, message = "Home view cannot exceed 80 characters")
    private String homeView;

    @NotNull(message = "Logs time value is required")
    private Boolean logsTime;
}
