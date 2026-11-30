package com.tuition.repository;

import com.tuition.entity.FinancialArchive;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface FinancialArchiveRepository extends JpaRepository<FinancialArchive, Long> {

    @Query("SELECT f FROM FinancialArchive f WHERE " +
           "(:entityType IS NULL OR f.entityType = :entityType) AND " +
           "(:fiscalYear IS NULL OR f.fiscalYear = :fiscalYear) AND " +
           "(:fiscalMonth IS NULL OR f.fiscalMonth = :fiscalMonth) " +
           "ORDER BY f.archivedAt DESC")
    Page<FinancialArchive> search(@Param("entityType") String entityType,
                                  @Param("fiscalYear") Integer fiscalYear,
                                  @Param("fiscalMonth") Integer fiscalMonth,
                                  Pageable pageable);
}
