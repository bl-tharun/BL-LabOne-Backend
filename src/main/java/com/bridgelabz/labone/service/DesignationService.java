
package com.bridgelabz.labone.service;

import com.bridgelabz.labone.dto.response.DesignationResponse;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Collection;
import java.util.Map;

public interface DesignationService {

    DesignationResponse getDesignationByCode(String code);

    /** One page of designations; q (optional) matches code or name, case-insensitively. */
    Page<DesignationResponse> getAllDesignations(String q, Pageable pageable);

    /** Rank of each known designation code among {@code codes}; unknown codes are left out of the map. */
    Map<String, Short> getRanksByCode(Collection<String> codes);
}
