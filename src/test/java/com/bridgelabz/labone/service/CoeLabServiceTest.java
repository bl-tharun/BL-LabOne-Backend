package com.bridgelabz.labone.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bridgelabz.labone.dto.request.CoeLabRequest;
import com.bridgelabz.labone.dto.response.CoeLabResponse;
import com.bridgelabz.labone.dto.response.ScopeContext;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.entity.CoeLab;
import com.bridgelabz.labone.entity.Location;
import com.bridgelabz.labone.exception.BusinessRuleException;
import com.bridgelabz.labone.exception.ConflictException;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.repository.CoeLabRepository;
import com.bridgelabz.labone.repository.LocationRepository;
import com.bridgelabz.labone.service.impl.CoeLabServiceImpl;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class CoeLabServiceTest {

    @Mock
    CoeLabRepository coeLabRepository;

    @Mock
    LocationRepository locationRepository;

    @Mock
    AppUserRepository appUserRepository;

    @Mock
    ScopeService scopeService;

    @Mock
    AuditService auditService;

    @InjectMocks
    CoeLabServiceImpl service;

    private Location location;
    private AppUser coeHead;

    @BeforeEach
    void setUp() {
        location = new Location("loc-1", "CHN", "Chennai", "COELAB", null, null);

        coeHead = new AppUser();
        coeHead.setId("f8f099df1cb2e8ca22b5d2510d218eed");
        coeHead.setStatus("ACTIVE");
        coeHead.setDesignationCode("COE_HEAD");
    }

    @Test
    void createCoeLab_savesWithValidCoeHead() {
        when(coeLabRepository.existsByCode("SRM-COE")).thenReturn(false);
        when(coeLabRepository.existsByNameIgnoreCase("SRM CoE")).thenReturn(false);
        when(locationRepository.findById("loc-1")).thenReturn(Optional.of(location));
        when(appUserRepository.findById("f8f099df1cb2e8ca22b5d2510d218eed")).thenReturn(Optional.of(coeHead));
        when(coeLabRepository.existsByHeadUserId("f8f099df1cb2e8ca22b5d2510d218eed")).thenReturn(false);
        when(coeLabRepository.save(any(CoeLab.class))).thenAnswer(inv -> inv.getArgument(0));

        CoeLabRequest request = buildRequest("  SRM-COE ", "SRM CoE", "SRMIST", "loc-1", coeHead.getId());
        CoeLabResponse response = service.createCoeLab(request);

        assertThat(response.getCode()).isEqualTo("SRM-COE");
        assertThat(response.getHeadUserId()).isEqualTo("f8f099df1cb2e8ca22b5d2510d218eed");
    }

    @Test
    void createCoeLab_duplicateCode_throwsConflict() {
        when(coeLabRepository.existsByCode("SRM-COE")).thenReturn(true);

        CoeLabRequest request = buildRequest("srm-coe", "SRM CoE", "SRMIST", "loc-1", null);
        assertThatThrownBy(() -> service.createCoeLab(request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("CoeLab code already exists");
    }

    @Test
    void createCoeLab_duplicateName_throwsConflict() {
        when(coeLabRepository.existsByCode("SRM-COE")).thenReturn(false);
        when(coeLabRepository.existsByNameIgnoreCase("SRM CoE")).thenReturn(true);

        CoeLabRequest request = buildRequest("SRM-COE", "SRM CoE", "SRMIST", "loc-1", null);
        assertThatThrownBy(() -> service.createCoeLab(request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("CoeLab name already exists");
    }

    @Test
    void createCoeLab_locationNotFound_throws404() {
        when(coeLabRepository.existsByCode("SRM-COE")).thenReturn(false);
        when(coeLabRepository.existsByNameIgnoreCase("SRM CoE")).thenReturn(false);
        when(locationRepository.findById("missing-loc")).thenReturn(Optional.empty());

        CoeLabRequest request = buildRequest("SRM-COE", "SRM CoE", "SRMIST", "missing-loc", null);
        assertThatThrownBy(() -> service.createCoeLab(request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void createCoeLab_headUserNotFound_throws404() {
        when(coeLabRepository.existsByCode("SRM-COE")).thenReturn(false);
        when(coeLabRepository.existsByNameIgnoreCase("SRM CoE")).thenReturn(false);
        when(locationRepository.findById("loc-1")).thenReturn(Optional.of(location));
        when(appUserRepository.findById("missing-user")).thenReturn(Optional.empty());

        CoeLabRequest request = buildRequest("SRM-COE", "SRM CoE", "SRMIST", "loc-1", "missing-user");
        assertThatThrownBy(() -> service.createCoeLab(request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void createCoeLab_headUserInactive_throws422() {
        coeHead.setStatus("INACTIVE");
        when(coeLabRepository.existsByCode("SRM-COE")).thenReturn(false);
        when(coeLabRepository.existsByNameIgnoreCase("SRM CoE")).thenReturn(false);
        when(locationRepository.findById("loc-1")).thenReturn(Optional.of(location));
        when(appUserRepository.findById(coeHead.getId())).thenReturn(Optional.of(coeHead));

        CoeLabRequest request = buildRequest("SRM-COE", "SRM CoE", "SRMIST", "loc-1", coeHead.getId());
        assertThatThrownBy(() -> service.createCoeLab(request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("ACTIVE");
    }

    @Test
    void createCoeLab_headUserWrongDesignation_throws422() {
        coeHead.setDesignationCode("ASE");
        when(coeLabRepository.existsByCode("SRM-COE")).thenReturn(false);
        when(coeLabRepository.existsByNameIgnoreCase("SRM CoE")).thenReturn(false);
        when(locationRepository.findById("loc-1")).thenReturn(Optional.of(location));
        when(appUserRepository.findById(coeHead.getId())).thenReturn(Optional.of(coeHead));

        CoeLabRequest request = buildRequest("SRM-COE", "SRM CoE", "SRMIST", "loc-1", coeHead.getId());
        assertThatThrownBy(() -> service.createCoeLab(request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("COE_HEAD");
    }

    @Test
    void createCoeLab_headUserAlreadyHeadsAnotherLab_throws422() {
        when(coeLabRepository.existsByCode("SRM-COE")).thenReturn(false);
        when(coeLabRepository.existsByNameIgnoreCase("SRM CoE")).thenReturn(false);
        when(locationRepository.findById("loc-1")).thenReturn(Optional.of(location));
        when(appUserRepository.findById(coeHead.getId())).thenReturn(Optional.of(coeHead));
        when(coeLabRepository.existsByHeadUserId(coeHead.getId())).thenReturn(true);

        CoeLabRequest request = buildRequest("SRM-COE", "SRM CoE", "SRMIST", "loc-1", coeHead.getId());
        assertThatThrownBy(() -> service.createCoeLab(request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("already heads");
    }

    @Test
    void getCoeLabById_found_returnsResponse() {
        CoeLab existing = new CoeLab("coe-1", "SRM-COE", "SRM CoE", "SRMIST", location, coeHead);
        when(coeLabRepository.findById("coe-1")).thenReturn(Optional.of(existing));

        CoeLabResponse response = service.getCoeLabById("coe-1");

        assertThat(response.getId()).isEqualTo("coe-1");
        assertThat(response.getCode()).isEqualTo("SRM-COE");
    }

    @Test
    void getCoeLabById_notFound_throws404() {
        when(coeLabRepository.findById("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getCoeLabById("missing"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getAllCoeLabs_blankQuery_callsFindAll() {
        CoeLab existing = new CoeLab("coe-1", "SRM-COE", "SRM CoE", "SRMIST", location, null);
        PageRequest pageable = PageRequest.of(0, 10);
        when(coeLabRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(existing), pageable, 1));

        Page<CoeLabResponse> page = service.getAllCoeLabs(null, pageable);

        assertThat(page.getTotalElements()).isEqualTo(1);
    }

    @Test
    void getAllCoeLabs_withQuery_callsSearch() {
        CoeLab existing = new CoeLab("coe-1", "SRM-COE", "SRM CoE", "SRMIST", location, null);
        PageRequest pageable = PageRequest.of(0, 10);
        when(coeLabRepository.findByCodeContainingIgnoreCaseOrNameContainingIgnoreCase("srm", "srm", pageable))
                .thenReturn(new PageImpl<>(List.of(existing), pageable, 1));

        Page<CoeLabResponse> page = service.getAllCoeLabs(" srm ", pageable);

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent().get(0).getName()).isEqualTo("SRM CoE");
    }

    @Test
    void createCoeLab_withoutHeadUser_savesSuccessfully() {
        when(coeLabRepository.existsByCode("SRM-COE")).thenReturn(false);
        when(coeLabRepository.existsByNameIgnoreCase("SRM CoE")).thenReturn(false);
        when(locationRepository.findById("loc-1")).thenReturn(Optional.of(location));
        when(coeLabRepository.save(any(CoeLab.class))).thenAnswer(inv -> inv.getArgument(0));

        CoeLabRequest request = buildRequest("SRM-COE", "SRM CoE", "SRMIST", "loc-1", null);
        CoeLabResponse response = service.createCoeLab(request);

        assertThat(response.getCode()).isEqualTo("SRM-COE");
        assertThat(response.getHeadUserId()).isNull();
    }

    @Test
    void updateCoeLab_notFound_throws404() {
        when(coeLabRepository.findById("missing")).thenReturn(Optional.empty());

        CoeLabRequest request = buildRequest("SRM-COE", "SRM CoE", "SRMIST", "loc-1", null);
        assertThatThrownBy(() -> service.updateCoeLab("missing", request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateCoeLab_duplicateCodeOnOtherId_throwsConflict() {
        CoeLab existing = new CoeLab("coe-1", "SRM-COE", "SRM CoE", "SRMIST", location, null);
        when(coeLabRepository.findById("coe-1")).thenReturn(Optional.of(existing));
        when(coeLabRepository.existsByCodeAndIdNot("GLA-COE", "coe-1")).thenReturn(true);

        CoeLabRequest request = buildRequest("GLA-COE", "SRM CoE", "SRMIST", "loc-1", null);
        assertThatThrownBy(() -> service.updateCoeLab("coe-1", request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("CoeLab code already exists");
    }

    @Test
    void updateCoeLab_duplicateNameOnOtherId_throwsConflict() {
        CoeLab existing = new CoeLab("coe-1", "SRM-COE", "SRM CoE", "SRMIST", location, null);
        when(coeLabRepository.findById("coe-1")).thenReturn(Optional.of(existing));
        when(coeLabRepository.existsByCodeAndIdNot("SRM-COE", "coe-1")).thenReturn(false);
        when(coeLabRepository.existsByNameIgnoreCaseAndIdNot("GLA CoE", "coe-1")).thenReturn(true);

        CoeLabRequest request = buildRequest("SRM-COE", "GLA CoE", "SRMIST", "loc-1", null);
        assertThatThrownBy(() -> service.updateCoeLab("coe-1", request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("CoeLab name already exists");
    }

    @Test
    void updateCoeLab_locationNotFound_throws404() {
        CoeLab existing = new CoeLab("coe-1", "SRM-COE", "SRM CoE", "SRMIST", location, null);
        when(coeLabRepository.findById("coe-1")).thenReturn(Optional.of(existing));
        when(coeLabRepository.existsByCodeAndIdNot("SRM-COE", "coe-1")).thenReturn(false);
        when(coeLabRepository.existsByNameIgnoreCaseAndIdNot("SRM CoE", "coe-1")).thenReturn(false);
        when(locationRepository.findById("missing-loc")).thenReturn(Optional.empty());

        CoeLabRequest request = buildRequest("SRM-COE", "SRM CoE", "SRMIST", "missing-loc", null);
        assertThatThrownBy(() -> service.updateCoeLab("coe-1", request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateCoeLab_headUserNotFound_throws404() {
        CoeLab existing = new CoeLab("coe-1", "SRM-COE", "SRM CoE", "SRMIST", location, null);
        when(coeLabRepository.findById("coe-1")).thenReturn(Optional.of(existing));
        when(coeLabRepository.existsByCodeAndIdNot("SRM-COE", "coe-1")).thenReturn(false);
        when(coeLabRepository.existsByNameIgnoreCaseAndIdNot("SRM CoE", "coe-1")).thenReturn(false);
        when(locationRepository.findById("loc-1")).thenReturn(Optional.of(location));
        when(appUserRepository.findById("missing-user")).thenReturn(Optional.empty());

        CoeLabRequest request = buildRequest("SRM-COE", "SRM CoE", "SRMIST", "loc-1", "missing-user");
        assertThatThrownBy(() -> service.updateCoeLab("coe-1", request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateCoeLab_headUserAlreadyHeadsDifferentLab_throws422() {
        coeHead.setCoeLabId("other-coe");
        CoeLab existing = new CoeLab("coe-1", "SRM-COE", "SRM CoE", "SRMIST", location, null);
        when(coeLabRepository.findById("coe-1")).thenReturn(Optional.of(existing));
        when(coeLabRepository.existsByCodeAndIdNot("SRM-COE", "coe-1")).thenReturn(false);
        when(coeLabRepository.existsByNameIgnoreCaseAndIdNot("SRM CoE", "coe-1")).thenReturn(false);
        when(locationRepository.findById("loc-1")).thenReturn(Optional.of(location));
        when(appUserRepository.findById(coeHead.getId())).thenReturn(Optional.of(coeHead));
        when(coeLabRepository.existsByHeadUserIdAndIdNot(coeHead.getId(), "coe-1")).thenReturn(true);

        CoeLabRequest request = buildRequest("SRM-COE", "SRM CoE", "SRMIST", "loc-1", coeHead.getId());
        assertThatThrownBy(() -> service.updateCoeLab("coe-1", request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("already heads");
    }

    @Test
    void updateCoeLab_keepingSameHeadUser_succeeds() {
        coeHead.setCoeLabId("coe-1");
        CoeLab existing = new CoeLab("coe-1", "SRM-COE", "SRM CoE", "SRMIST", location, coeHead);
        when(coeLabRepository.findById("coe-1")).thenReturn(Optional.of(existing));
        when(coeLabRepository.existsByCodeAndIdNot("SRM-COE", "coe-1")).thenReturn(false);
        when(coeLabRepository.existsByNameIgnoreCaseAndIdNot("SRM CoE Updated", "coe-1")).thenReturn(false);
        when(locationRepository.findById("loc-1")).thenReturn(Optional.of(location));
        when(coeLabRepository.save(any(CoeLab.class))).thenAnswer(inv -> inv.getArgument(0));

        CoeLabRequest request = buildRequest("SRM-COE", "SRM CoE Updated", "SRMIST", "loc-1", coeHead.getId());
        CoeLabResponse response = service.updateCoeLab("coe-1", request);

        assertThat(response.getName()).isEqualTo("SRM CoE Updated");
        assertThat(response.getHeadUserId()).isEqualTo(coeHead.getId());
    }

    @Test
    void updateCoeLab_unchangedHeadNoLongerActive_stillSaves() {
        coeHead.setStatus("INACTIVE");
        CoeLab existing = new CoeLab("coe-1", "SRM-COE", "SRM CoE", "SRMIST", location, coeHead);
        when(coeLabRepository.findById("coe-1")).thenReturn(Optional.of(existing));
        when(coeLabRepository.existsByCodeAndIdNot("SRM-COE", "coe-1")).thenReturn(false);
        when(coeLabRepository.existsByNameIgnoreCaseAndIdNot("SRM CoE Renamed", "coe-1")).thenReturn(false);
        when(locationRepository.findById("loc-1")).thenReturn(Optional.of(location));
        when(coeLabRepository.save(any(CoeLab.class))).thenAnswer(inv -> inv.getArgument(0));

        CoeLabRequest request = buildRequest("srm-coe", "SRM CoE Renamed", "SRMIST", "loc-1", coeHead.getId());
        CoeLabResponse response = service.updateCoeLab("coe-1", request);

        assertThat(response.getName()).isEqualTo("SRM CoE Renamed");
        assertThat(response.getCode()).isEqualTo("SRM-COE");
    }

    @Test
    void deleteCoeLab_withoutManageCoeLabs_throwsAccessDenied() {
        ScopeContext coo = scopeWith(Set.of("MANAGE_LOCATIONS"));
        when(scopeService.currentScope()).thenReturn(coo);
        when(scopeService.hasPermission(coo, "MANAGE_COE_LABS")).thenReturn(false);

        assertThatThrownBy(() -> service.deleteCoeLab("coe-1"))
                .isInstanceOf(AccessDeniedException.class);
        verify(coeLabRepository, never()).delete(any());
    }

    @Test
    void deleteCoeLab_notFound_throws404() {
        allowManageCoeLabs();
        when(coeLabRepository.findById("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteCoeLab("missing"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteCoeLab_inUseByProjects_throwsConflict() {
        allowManageCoeLabs();
        CoeLab existing = new CoeLab("coe-1", "SRM-COE", "SRM CoE", "SRMIST", location, null);
        when(coeLabRepository.findById("coe-1")).thenReturn(Optional.of(existing));
        when(coeLabRepository.countProjectsByCoeLabId("coe-1")).thenReturn(1L);

        assertThatThrownBy(() -> service.deleteCoeLab("coe-1"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("projects");

        verify(coeLabRepository, never()).delete(any());
    }

    @Test
    void deleteCoeLab_inUseByUsers_throwsConflict() {
        allowManageCoeLabs();
        CoeLab existing = new CoeLab("coe-1", "SRM-COE", "SRM CoE", "SRMIST", location, null);
        when(coeLabRepository.findById("coe-1")).thenReturn(Optional.of(existing));
        when(coeLabRepository.countProjectsByCoeLabId("coe-1")).thenReturn(0L);
        when(appUserRepository.existsByCoeLabId("coe-1")).thenReturn(true);

        assertThatThrownBy(() -> service.deleteCoeLab("coe-1"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("users");

        verify(coeLabRepository, never()).delete(any());
    }

    @Test
    void deleteCoeLab_unused_deletesSuccessfully() {
        allowManageCoeLabs();
        CoeLab existing = new CoeLab("coe-1", "SRM-COE", "SRM CoE", "SRMIST", location, null);
        when(coeLabRepository.findById("coe-1")).thenReturn(Optional.of(existing));
        when(coeLabRepository.countProjectsByCoeLabId("coe-1")).thenReturn(0L);
        when(appUserRepository.existsByCoeLabId("coe-1")).thenReturn(false);

        service.deleteCoeLab("coe-1");

        verify(coeLabRepository).delete(existing);
    }

    private void allowManageCoeLabs() {
        ScopeContext cto = scopeWith(Set.of("MANAGE_COE_LABS"));
        when(scopeService.currentScope()).thenReturn(cto);
        when(scopeService.hasPermission(cto, "MANAGE_COE_LABS")).thenReturn(true);
    }

    private static ScopeContext scopeWith(Set<String> permissions) {
        return new ScopeContext("caller-1", "CTO", (short) 90, "BELOW_CTO", permissions,
                null, null, false, Set.of(), Set.of(), Set.of());
    }

    private static CoeLabRequest buildRequest(
            String code, String name, String university, String locationId, String headUserId) {
        CoeLabRequest request = new CoeLabRequest();
        request.setCode(code);
        request.setName(name);
        request.setUniversity(university);
        request.setLocationId(locationId);
        request.setHeadUserId(headUserId);
        return request;
    }
}
