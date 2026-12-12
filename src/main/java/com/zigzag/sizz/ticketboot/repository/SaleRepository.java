package com.zigzag.sizz.ticketboot.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import com.zigzag.sizz.ticketboot.model.Sale;
import com.zigzag.sizz.ticketboot.model.Shift;

public interface SaleRepository extends JpaRepository<Sale, UUID> {

    long countByShiftAndStatus(Shift shift, String status);

    Optional<Sale> findByFolio(String folio);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sale s where s.folio = :folio")
    Optional<Sale> findByFolioForUpdate(@Param("folio") String folio);

    @Query("select s.shift.id from Sale s where s.folio = :folio")
    Optional<UUID> findShiftIdByFolio(@Param("folio") String folio);
    boolean existsByFolio(String folio);
    List<Sale> findByShift(Shift shift);
    List<Sale> findByVisitDate(LocalDate visitDate);
    List<Sale> findByStatus(String status);

    Page<Sale> findByVisitDateAndStatus(LocalDate visitDate, String status, Pageable pageable);
    Page<Sale> findByVisitDate(LocalDate visitDate, Pageable pageable);
    Page<Sale> findByStatus(String status, Pageable pageable);

    default Page<Sale> search(LocalDate date, String status, Pageable pageable) {
        if (date != null && status != null) {
            return findByVisitDateAndStatus(date, status, pageable);
        }
        if (date != null) {
            return findByVisitDate(date, pageable);
        }
        if (status != null) {
            return findByStatus(status, pageable);
        }
        return findAll(pageable);
    }

    // Para el historial: ventas de un día, más recientes primero
    List<Sale> findByVisitDateOrderByCreatedAtDesc(LocalDate visitDate);
    
    // Para el corte de caja: total en efectivo de un turno (ventas no canceladas)
    @Query("""
        SELECT COALESCE(SUM(s.cashAmount), 0) FROM Sale s
        WHERE s.shift = :shift AND s.status = 'COMPLETED'
        """)
    Long sumCashByShift(@Param("shift") Shift shift);
    @Query("""
        SELECT COALESCE(SUM(s.cardAmount), 0) FROM Sale s
        WHERE s.shift = :shift AND s.status = 'COMPLETED'
        """)
    Long sumCardByShift(@Param("shift") Shift shift);
}
