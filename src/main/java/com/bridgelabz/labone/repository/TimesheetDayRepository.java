package com.bridgelabz.labone.repository;

import com.bridgelabz.labone.entity.TimesheetDay;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface TimesheetDayRepository
        extends JpaRepository<TimesheetDay, String> {

    boolean existsByUser_IdAndWorkDate(String userId, LocalDate workDate);

    boolean existsByUser_IdAndWorkDateAndIdNot(
            String userId, LocalDate workDate, String id);

    List<TimesheetDay> findByUser_IdOrderByWorkDateDesc(String userId);

}