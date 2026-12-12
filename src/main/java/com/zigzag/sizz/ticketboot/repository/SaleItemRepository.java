package com.zigzag.sizz.ticketboot.repository;
import com.zigzag.sizz.ticketboot.model.Sale;
import com.zigzag.sizz.ticketboot.model.SaleItem;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface SaleItemRepository extends JpaRepository<SaleItem, UUID> {

    List<SaleItem> findBySale(Sale sale);

    void deleteBySale(Sale sale);
}

