package com.bridgelabz.labone.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.bridgelabz.labone.entity.AppUser;

@Repository
public interface AppUserRepository extends JpaRepository<AppUser, String> {

    boolean existsByEmail(String email);

    boolean existsByEmailAndIdNot(String email, String id);

    Optional<AppUser> findByEmail(String email);

    boolean existsByManagerIdAndStatus(String managerId, String status);

    boolean existsByLocationId(String locationId);

    boolean existsByCoeLabId(String coeLabId);

    List<AppUser> findByManagerId(String managerId);

    @Query("SELECT u.id, u.managerId FROM AppUser u")
    List<Object[]> findAllIdAndManagerId();

    @Query("""
            SELECT u.id FROM AppUser u
            JOIN Designation d ON d.code = u.designationCode
            WHERE d.rank < :rank
            """)
    List<String> findUserIdsByDesignationRankLessThan(@Param("rank") short rank);

    @Query("""
            SELECT u.id FROM AppUser u
            WHERE u.locationId = :locationId
              AND LOWER(u.status) = 'active'
            """)
    List<String> findActiveUserIdsByLocationId(@Param("locationId") String locationId);

    default Page<AppUser> findWithFilters(
            String q,
            String locationId,
            String coeLabId,
            String designationCode,
            String status,
            Pageable pageable) {
        return findWithFilters(q, locationId, coeLabId, designationCode, status, false, List.of(""), pageable);
    }

    @Query("""
            SELECT u FROM AppUser u
            WHERE (:q IS NULL OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :q, '%'))
                               OR LOWER(u.email) LIKE LOWER(CONCAT('%', :q, '%')))
            AND (:locationId IS NULL OR u.locationId = :locationId)
            AND (:coeLabId IS NULL OR u.coeLabId = :coeLabId)
            AND (:designationCode IS NULL OR u.designationCode = :designationCode)
            AND (:status IS NULL OR u.status = :status)
            AND (:scoped = false OR u.id IN :visibleUserIds)
            """)
    Page<AppUser> findWithFilters(
            @Param("q") String q,
            @Param("locationId") String locationId,
            @Param("coeLabId") String coeLabId,
            @Param("designationCode") String designationCode,
            @Param("status") String status,
            @Param("scoped") boolean scoped,
            @Param("visibleUserIds") Collection<String> visibleUserIds,
            Pageable pageable);

    @Query("""
            SELECT DISTINCT u FROM AppUser u
            JOIN UserSkill us ON us.userId = u.id
            JOIN Skill s ON s.id = us.skillId
            WHERE LOWER(s.name) = LOWER(:skillName)
            AND (:q IS NULL OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :q, '%'))
                               OR LOWER(u.email) LIKE LOWER(CONCAT('%', :q, '%')))
            AND (:locationId IS NULL OR u.locationId = :locationId)
            AND (:coeLabId IS NULL OR u.coeLabId = :coeLabId)
            AND (:designationCode IS NULL OR u.designationCode = :designationCode)
            AND (:status IS NULL OR u.status = :status)
            AND (:scoped = false OR u.id IN :visibleUserIds)
            """)
    Page<AppUser> findWithFiltersAndSkill(
            @Param("q") String q,
            @Param("locationId") String locationId,
            @Param("coeLabId") String coeLabId,
            @Param("designationCode") String designationCode,
            @Param("status") String status,
            @Param("skillName") String skillName,
            @Param("scoped") boolean scoped,
            @Param("visibleUserIds") Collection<String> visibleUserIds,
            Pageable pageable);
}
