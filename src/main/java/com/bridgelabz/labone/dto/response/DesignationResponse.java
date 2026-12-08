
package com.bridgelabz.labone.dto.response;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class DesignationResponse {

    private String code;

    private String name;

    private Short rank;

    private String homeView;

    private Boolean logsTime;
}
