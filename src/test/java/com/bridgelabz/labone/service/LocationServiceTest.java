package com.bridgelabz.labone.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bridgelabz.labone.dto.request.LocationRequest;
import com.bridgelabz.labone.dto.response.LocationResponse;
import com.bridgelabz.labone.entity.Location;
import com.bridgelabz.labone.exception.ConflictException;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.repository.CoeLabRepository;
import com.bridgelabz.labone.repository.LocationRepository;
import com.bridgelabz.labone.service.impl.LocationServiceImpl;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class LocationServiceTest {
    @Mock
    LocationRepository locationRepository;
    @Mock
    CoeLabRepository coeLabRepository;
    @Mock
    AppUserRepository appUserRepository;
    @Mock
    AuditService auditService;
    @InjectMocks
    LocationServiceImpl service;
    @Test
    void createLocation_uppercasesCodeAndSaves() {
        when(locationRepository.existsByCode("BLR-LAB")).thenReturn(false);
        when(locationRepository.existsByNameIgnoreCase("Bangalore")).thenReturn(false);
        when(locationRepository.save(any(Location.class))).thenAnswer(inv -> inv.getArgument(0));
        LocationRequest request = buildRequest("  blr-lab ", " Bangalore ", " HeadOffice ");
        LocationResponse response = service.createLocation(request);
        assertThat(response.getCode()).isEqualTo("BLR-LAB");
        assertThat(response.getName()).isEqualTo("Bangalore");
        assertThat(response.getKind()).isEqualTo("HeadOffice");
    }
    @Test
    void createLocation_duplicateCode_throwsConflict() {
        when(locationRepository.existsByCode("BLR-LAB")).thenReturn(true);

        LocationRequest request = buildRequest("blr-lab", "Bangalore", "HeadOffice");
        assertThatThrownBy(() -> service.createLocation(request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Location code already exists");

        verify(locationRepository, never()).save(any());
    }

    @Test
    void createLocation_duplicateName_throwsConflict() {
        when(locationRepository.existsByCode("BLR-LAB")).thenReturn(false);
        when(locationRepository.existsByNameIgnoreCase("Bangalore")).thenReturn(true);

        LocationRequest request = buildRequest("BLR-LAB", "Bangalore", "HeadOffice");
        assertThatThrownBy(() -> service.createLocation(request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Location name already exists");

        verify(locationRepository, never()).save(any());
    }

    @Test
    void getLocationById_found_returnsResponse() {
        Location existing = new Location("loc-1", "BLR-LAB", "Bangalore", "HeadOffice", null, null);
        when(locationRepository.findById("loc-1")).thenReturn(Optional.of(existing));

        LocationResponse response = service.getLocationById("loc-1");

        assertThat(response.getId()).isEqualTo("loc-1");
        assertThat(response.getCode()).isEqualTo("BLR-LAB");
    }

    @Test
    void getLocationById_notFound_throws404() {
        when(locationRepository.findById("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getLocationById("missing"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getAllLocations_blankQuery_callsFindAll() {
        Location existing = new Location("loc-1", "BLR-LAB", "Bangalore", "HeadOffice", null, null);
        PageRequest pageable = PageRequest.of(0, 10);
        when(locationRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(existing), pageable, 1));

        Page<LocationResponse> page = service.getAllLocations("  ", pageable);

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent().get(0).getCode()).isEqualTo("BLR-LAB");
    }

    @Test
    void getAllLocations_withQuery_callsSearch() {
        Location existing = new Location("loc-1", "BLR-LAB", "Bangalore", "HeadOffice", null, null);
        PageRequest pageable = PageRequest.of(0, 10);
        when(locationRepository.findByCodeContainingIgnoreCaseOrNameContainingIgnoreCase("blr", "blr", pageable))
                .thenReturn(new PageImpl<>(List.of(existing), pageable, 1));

        Page<LocationResponse> page = service.getAllLocations(" blr ", pageable);

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent().get(0).getName()).isEqualTo("Bangalore");
    }

    @Test
    void updateLocation_validRequest_updatesAndReturnsResponse() {
        Location existing = new Location("loc-1", "BLR-LAB", "Bangalore", "HeadOffice", null, null);
        when(locationRepository.findById("loc-1")).thenReturn(Optional.of(existing));
        when(locationRepository.existsByCodeAndIdNot("BLR", "loc-1")).thenReturn(false);
        when(locationRepository.existsByNameIgnoreCaseAndIdNot("Bengaluru", "loc-1")).thenReturn(false);
        when(locationRepository.save(any(Location.class))).thenAnswer(inv -> inv.getArgument(0));

        LocationRequest request = buildRequest(" blr ", " Bengaluru ", "   ");
        LocationResponse response = service.updateLocation("loc-1", request);

        assertThat(response.getCode()).isEqualTo("BLR");
        assertThat(response.getName()).isEqualTo("Bengaluru");
        assertThat(response.getKind()).isNull();
    }

    @Test
    void updateLocation_notFound_throws404() {
        when(locationRepository.findById("missing")).thenReturn(Optional.empty());

        LocationRequest request = buildRequest("BLR-LAB", "Bangalore", "HeadOffice");
        assertThatThrownBy(() -> service.updateLocation("missing", request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateLocation_duplicateCodeOnOtherId_throwsConflict() {
        Location existing = new Location("loc-1", "BLR-LAB", "Bangalore", "HeadOffice", null, null);
        when(locationRepository.findById("loc-1")).thenReturn(Optional.of(existing));
        when(locationRepository.existsByCodeAndIdNot("MUM-LAB", "loc-1")).thenReturn(true);

        LocationRequest request = buildRequest("mum-lab", "Bangalore", "HeadOffice");
        assertThatThrownBy(() -> service.updateLocation("loc-1", request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Location code already exists");
    }

    @Test
    void updateLocation_duplicateNameOnOtherId_throwsConflict() {
        Location existing = new Location("loc-1", "BLR-LAB", "Bangalore", "HeadOffice", null, null);
        when(locationRepository.findById("loc-1")).thenReturn(Optional.of(existing));
        when(locationRepository.existsByCodeAndIdNot("BLR-LAB", "loc-1")).thenReturn(false);
        when(locationRepository.existsByNameIgnoreCaseAndIdNot("Mumbai", "loc-1")).thenReturn(true);

        LocationRequest request = buildRequest("BLR-LAB", "Mumbai", "HeadOffice");
        assertThatThrownBy(() -> service.updateLocation("loc-1", request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Location name already exists");
    }

    @Test
    void deleteLocation_notFound_throws404() {
        when(locationRepository.findById("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteLocation("missing"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteLocation_inUseByUsers_throwsConflict() {
        Location existing = new Location("loc-1", "BLR-LAB", "Bangalore", "HeadOffice", null, null);
        when(locationRepository.findById("loc-1")).thenReturn(Optional.of(existing));
        when(appUserRepository.existsByLocationId("loc-1")).thenReturn(true);

        assertThatThrownBy(() -> service.deleteLocation("loc-1"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("users");

        verify(locationRepository, never()).delete(any());
    }

    @Test
    void deleteLocation_inUseByCoeLabs_throwsConflict() {
        Location existing = new Location("loc-1", "BLR-LAB", "Bangalore", "HeadOffice", null, null);
        when(locationRepository.findById("loc-1")).thenReturn(Optional.of(existing));
        when(appUserRepository.existsByLocationId("loc-1")).thenReturn(false);
        when(coeLabRepository.existsByLocation_Id("loc-1")).thenReturn(true);

        assertThatThrownBy(() -> service.deleteLocation("loc-1"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("CoE labs");

        verify(locationRepository, never()).delete(any());
    }

    @Test
    void deleteLocation_inUseByProjects_throwsConflict() {
        Location existing = new Location("loc-1", "BLR-LAB", "Bangalore", "HeadOffice", null, null);
        when(locationRepository.findById("loc-1")).thenReturn(Optional.of(existing));
        when(appUserRepository.existsByLocationId("loc-1")).thenReturn(false);
        when(coeLabRepository.existsByLocation_Id("loc-1")).thenReturn(false);
        when(locationRepository.countProjectsByLocationId("loc-1")).thenReturn(2L);

        assertThatThrownBy(() -> service.deleteLocation("loc-1"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("projects");

        verify(locationRepository, never()).delete(any());
    }

    @Test
    void deleteLocation_unused_deletesSuccessfully() {
        Location existing = new Location("loc-1", "BLR-LAB", "Bangalore", "HeadOffice", null, null);
        when(locationRepository.findById("loc-1")).thenReturn(Optional.of(existing));
        when(appUserRepository.existsByLocationId("loc-1")).thenReturn(false);
        when(coeLabRepository.existsByLocation_Id("loc-1")).thenReturn(false);
        when(locationRepository.countProjectsByLocationId("loc-1")).thenReturn(0L);

        service.deleteLocation("loc-1");

        verify(locationRepository).delete(existing);
    }

    private static LocationRequest buildRequest(String code, String name, String kind) {
        LocationRequest request = new LocationRequest();
        request.setCode(code);
        request.setName(name);
        request.setKind(kind);
        return request;
    }
}
