
package com.bridgelabz.labone.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
public class CoeLabRequest {

    @NotBlank(message = "CoE Lab code is required")
    @Size(max = 40, message = "CoE Lab code cannot exceed 40 characters")
    private String code;

    @NotBlank(message = "CoE Lab name is required")
    @Size(max = 120, message = "CoE Lab name cannot exceed 120 characters")
    private String name;

    @NotBlank(message = "University name is required")
    @Size(max = 160, message = "University name cannot exceed 160 characters")
    private String university;

    @NotBlank(message = "Location ID is required")
    @Pattern(
            regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$",
            message = "Location ID must be a valid UUID"
    )
    private String locationId;

    @Pattern(
            regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$",
            message = "Head user ID must be a valid UUID"
    )
    private String headUserId;
}
