
package com.bridgelabz.labone.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
public class AppUserRequest {

    @NotBlank(message = "Email is required")
    @Email(message = "Enter a valid email address")
    @Size(max = 254, message = "Email cannot exceed 254 characters")
    private String email;

    @NotBlank(message = "Full name is required")
    @Size(max = 160, message = "Full name cannot exceed 160 characters")
    private String fullName;

    @NotBlank(message = "Designation code is required")
    @Size(max = 40, message = "Designation code cannot exceed 40 characters")
    private String designationCode;

    @Pattern(
            regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$",
            message = "Location ID must be a valid UUID"
    )
    private String locationId;

    @Pattern(
            regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$",
            message = "CoE Lab ID must be a valid UUID"
    )
    private String coeLabId;

    @Size(max = 40, message = "Base code cannot exceed 40 characters")
    private String baseCode;

    @Pattern(
            regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$",
            message = "Manager ID must be a valid UUID"
    )
    private String managerId;
}
