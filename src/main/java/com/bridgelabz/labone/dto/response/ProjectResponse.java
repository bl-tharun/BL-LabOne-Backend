package com.bridgelabz.labone.dto.response;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProjectResponse {

    private String id;
    private String name;
    private String type;
    private String coeLabId;
    private String leadId;
    private String status;
    private LocalDate startDate;
    private LocalDate endDate;
}