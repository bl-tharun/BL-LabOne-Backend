package com.bridgelabz.labone.repository;

import com.bridgelabz.labone.entity.TimesheetDay;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TimesheetDayRepository extends JpaRepository<TimesheetDay, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM TimesheetDay d WHERE d.userId = :userId AND d.workDate = :workDate")
    Optional<TimesheetDay> findForUpdateByUserIdAndWorkDate(
            @Param("userId") String userId,
            @Param("workDate") LocalDate workDate);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM TimesheetDay d WHERE d.id = :id")
    Optional<TimesheetDay> findForUpdateById(@Param("id") String id);

    Optional<TimesheetDay> findByUserIdAndWorkDate(String userId, LocalDate workDate);

    List<TimesheetDay> findByUserIdAndWorkDateBetweenOrderByWorkDateAsc(
            String userId, LocalDate start, LocalDate end);
}
