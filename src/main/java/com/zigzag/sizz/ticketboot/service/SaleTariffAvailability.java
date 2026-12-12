package com.zigzag.sizz.ticketboot.service;

import com.zigzag.sizz.admin.service.MuseumCapacity;
import com.zigzag.sizz.catalog.model.Tariff;
import com.zigzag.sizz.catalog.repository.TariffRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

final class SaleTariffAvailability {
    private SaleTariffAvailability() {}

    static Map<UUID, Tariff> validate(TariffRepository repository, Map<UUID, Long> quantities,
                                      LocalDate visitDate, HttpStatus unavailableStatus, boolean completingSale,
                                      MuseumCapacity museumCapacity) {
        LocalDate today = LocalDate.now(ZoneId.of("America/Mexico_City"));
        Map<UUID, Tariff> tariffs = new HashMap<>();
        // Keep locks until items are saved. Consistent order avoids deadlocks between checkouts.
        for (UUID id : quantities.keySet().stream().sorted().toList()) {
            Tariff tariff = repository.findByIdForUpdate(id)
                    .orElseThrow(() -> new ResponseStatusException(
                            unavailableStatus == HttpStatus.CONFLICT ? HttpStatus.NOT_FOUND : unavailableStatus,
                            "No se encontró la tarifa."));
            if (!tariff.isActive()
                    || (tariff.getActivity() != null && !tariff.getActivity().isActive())
                    || (tariff.getVisitorType() != null && !tariff.getVisitorType().isActive())
                    || tariff.getValidFrom().isAfter(visitDate)
                    || (tariff.getValidUntil() != null && tariff.getValidUntil().isBefore(visitDate))
                    || (completingSale && !tariff.isOnSale(today))) {
                throw new ResponseStatusException(unavailableStatus,
                        "Una tarifa ya no está disponible para la fecha seleccionada.");
            }
            long quantity = quantities.get(id);
            Integer maxPerSale = tariff.usesMuseumCapacity() ? null : tariff.getMaxPerSale();
            if (completingSale && maxPerSale != null && quantity > maxPerSale) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Se excedió el máximo de boletos por venta.");
            }
            Integer capacity = tariff.getTotalCapacity();
            if (completingSale && capacity != null && quantity > capacity - repository.countSoldTickets(id)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "La tarifa no tiene cupo suficiente.");
            }
            tariffs.put(id, tariff);
        }
        if (completingSale && tariffs.values().stream().anyMatch(tariff -> tariff.getActivity() == null)) {
            int limit = museumCapacity.lockCurrent();
            // El acceso registra el folio completo, incluso si combina tarifas.
            long ticketCount = quantities.values().stream().mapToLong(Long::longValue).sum();
            if (ticketCount > limit) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "La venta supera el máximo de boletos por venta de " + limit + " según el aforo del museo.");
            }
        }
        return tariffs;
    }
}
