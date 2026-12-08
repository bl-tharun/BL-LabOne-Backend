
package com.bridgelabz.labone.dto.response;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CoeLabResponse {

    private String id;

    private String code;

    private String name;

    private String university;

    private String locationId;

    private String headUserId;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
