
package com.bridgelabz.labone.dto.response;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AppUserResponse {

    private String id;
    private String email;
    private String fullName;
    private String designationCode;
    private String locationId;
    private String coeLabId;
    private String baseCode;
    private String managerId;
}
