package com.zigzag.sizz.ticketboot.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.zigzag.sizz.ticketboot.dto.SaleItemResponse;
import com.zigzag.sizz.ticketboot.model.Sale;
import com.zigzag.sizz.ticketboot.repository.SaleItemRepository;
import com.zigzag.sizz.ticketboot.repository.SaleRepository;

@Service
public class SaleItemService {

    private final SaleItemRepository saleItemRepository;
    private final SaleRepository saleRepository;

    public SaleItemService(SaleItemRepository saleItemRepository,
                           SaleRepository saleRepository) {
        this.saleItemRepository = saleItemRepository;
        this.saleRepository = saleRepository;
    }

    @Transactional(readOnly = true)
    public List<SaleItemResponse> getByFolio(String folio) {
        Sale sale = saleRepository.findByFolio(folio)
                .orElseThrow(() -> new IllegalArgumentException("Sale not found"));
        return saleItemRepository.findBySale(sale)
                .stream()
                .map(SaleItemResponse::fromEntity)
                .toList();
    }
}