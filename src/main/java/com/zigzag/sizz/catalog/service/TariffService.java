package com.zigzag.sizz.catalog.service;

import com.zigzag.sizz.admin.service.MuseumCapacity;
import com.zigzag.sizz.catalog.dto.TariffRequest;
import com.zigzag.sizz.catalog.dto.TariffResponse;
import com.zigzag.sizz.catalog.model.Activity;
import com.zigzag.sizz.catalog.model.Tariff;
import com.zigzag.sizz.catalog.model.VisitorType;
import com.zigzag.sizz.catalog.repository.ActivityRepository;
import com.zigzag.sizz.catalog.repository.TariffRepository;
import com.zigzag.sizz.catalog.repository.VisitorTypeRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Stream;

@Service
public class TariffService {

    private final TariffRepository tariffRepository;
    private final ActivityRepository activityRepository;
    private final VisitorTypeRepository visitorTypeRepository;

    private final MuseumCapacity museumCapacity;

    public TariffService(MuseumCapacity museumCapacity, TariffRepository tariffRepository,
                         ActivityRepository activityRepository,
                         VisitorTypeRepository visitorTypeRepository) {
        this.museumCapacity = museumCapacity;
        this.tariffRepository = tariffRepository;
        this.activityRepository = activityRepository;
        this.visitorTypeRepository = visitorTypeRepository;
    }

    @Transactional(readOnly = true)
    public List<TariffResponse> getAll() {
        Integer capacity = museumCapacity.current();
        return tariffRepository.findByActiveTrue()
                .stream()
                .map(tariff -> TariffResponse.fromEntity(tariff, capacity))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TariffResponse> getAllForAdministration() {
        Integer capacity = museumCapacity.current();
        return tariffRepository.findAllByOrderByCreatedAtDescIdDesc().stream()
                .map(tariff -> TariffResponse.fromEntity(tariff, capacity))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TariffResponse> getByActivity(UUID activityId) {
        Integer capacity = museumCapacity.current();
        Activity activity = activityRepository.findById(activityId)
                .orElseThrow(() -> new IllegalArgumentException("Activity not found"));
        return Stream.concat(tariffRepository.findByActivityAndActiveTrue(activity).stream(),
                        tariffRepository.findByActivityIsNullAndActiveTrue().stream())
                .map(tariff -> TariffResponse.fromEntity(tariff, capacity))
                .toList();
    }

    @Transactional(readOnly = true)
    public TariffResponse getById(UUID id) {
        Integer capacity = museumCapacity.current();
        return tariffRepository.findById(id)
                .map(tariff -> TariffResponse.fromEntity(tariff, capacity))
                .orElseThrow(() -> new IllegalArgumentException("Tariff not found"));
    }

    @Transactional
    public TariffResponse createTariff(TariffRequest request) {
        validateDates(request);
        boolean seasonal = Boolean.TRUE.equals(request.seasonSpecial());
        if (seasonal || request.activityId() != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Los boletos nuevos son permanentes y de entrada general.");
        }
        validateScope(request, seasonal);
        VisitorType visitorType = generalVisitor(request.visitorTypeId());
        validateOverlap(null, visitorType, request.validFrom(), request.validUntil(), new UUID(0, 0));
        Tariff tariff = new Tariff(
                null,
                visitorType,
                request.price(),
                request.validFrom(),
                request.validUntil(),
                true,
                Instant.now()
        );
        int capacity = museumCapacity.lockCurrent();
        configureTicket(tariff, request);
        return TariffResponse.fromEntity(tariffRepository.save(tariff), capacity);
    }

    @Transactional
    public TariffResponse updateTariff(UUID id, TariffRequest request) {
        return updateTariff(id, request, true);
    }

    @Transactional
    public TariffResponse updateTariffPreservingStatus(UUID id, TariffRequest request) {
        return updateTariff(id, request, false);
    }

    private TariffResponse updateTariff(UUID id, TariffRequest request, boolean activate) {
        validateDates(request);
        Tariff tariff = lockTariff(id);
        boolean seasonal = request.seasonSpecial() == null ? tariff.isSeasonSpecial() : request.seasonSpecial();
        if (seasonal && !tariff.isSeasonSpecial() || !java.util.Objects.equals(request.activityId(),
                tariff.getActivity() == null ? null : tariff.getActivity().getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se puede cambiar el alcance del boleto.");
        }
        validateScope(request, seasonal);
        Activity activity = request.activityId() == null ? null : lockActivity(request.activityId());
        VisitorType visitorType = !seasonal && activity == null ? generalVisitor(request.visitorTypeId())
                : request.visitorTypeId() == null ? null
                : visitorTypeRepository.findById(request.visitorTypeId())
                        .orElseThrow(() -> new IllegalArgumentException("Visitor type not found"));

        boolean active = activate || tariff.isActive();
        Integer capacity = !seasonal && activity == null ? Integer.valueOf(museumCapacity.lockCurrent()) : null;
        configureTicket(tariff, request);
        if (active && !tariff.isSeasonSpecial()) {
            validateOverlap(activity, visitorType, request.validFrom(), request.validUntil(), id);
        }
        tariff.updateTariff(activity, visitorType, request.price(), request.validFrom(), request.validUntil(), active);
        return TariffResponse.fromEntity(tariff, capacity);
    }

    @Transactional
    public TariffResponse activate(UUID id) {
        Tariff tariff = lockTariff(id);
        if (!tariff.isSeasonSpecial()) {
            Activity activity = tariff.getActivity() == null ? null : lockActivity(tariff.getActivity().getId());
            if (activity == null) generalVisitor(tariff.getVisitorType().getId());
            validateOverlap(activity, tariff.getVisitorType(), tariff.getValidFrom(), tariff.getValidUntil(), id);
        }
        tariff.setActive(true);
        return TariffResponse.fromEntity(tariff, museumCapacity.current());
    }

    @Transactional
    public void deactivate(UUID id) {
        lockTariff(id).setActive(false);
    }

    private Tariff lockTariff(UUID id) {
        return tariffRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tarifa no encontrada."));
    }

    private Activity lockActivity(UUID id) {
        return activityRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new IllegalArgumentException("Activity not found"));
    }

    private VisitorType generalVisitor(UUID id) {
        return visitorTypeRepository.findByIdForUpdate(id)
                .filter(type -> type.isActive() && List.of("NINO", "NINA", "ADOLESCENTE", "ADULTO", "ADULTO_MAYOR").contains(type.getCode()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selecciona un tipo de visitante vigente para entrada general."));
    }

    private void configureTicket(Tariff tariff, TariffRequest request) {
        // Older clients only send the original tariff fields.
        if (request.seasonSpecial() == null && request.ticketName() == null && request.internalCode() == null
                && request.description() == null && request.totalCapacity() == null && request.maxPerSale() == null
                && request.saleStartsOn() == null && request.saleEndsOn() == null
                && request.includesGeneralExperiences() == null) {
            if (tariff.isSeasonSpecial() && request.validUntil() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indica el fin de vigencia de acceso.");
            }
            return;
        }
        boolean seasonal = request.seasonSpecial() == null ? tariff.isSeasonSpecial() : request.seasonSpecial();
        String name = trimToNull(request.ticketName());
        String code = trimToNull(request.internalCode());
        if (seasonal && (name == null || code == null || request.saleStartsOn() == null
                || request.saleEndsOn() == null || request.validUntil() == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "El boleto de temporada requiere nombre, código y fechas completas.");
        }
        if (request.saleStartsOn() != null && request.saleEndsOn() != null
                && request.saleEndsOn().isBefore(request.saleStartsOn())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El fin de venta debe ser igual o posterior al inicio.");
        }
        if (code != null) {
            code = code.toUpperCase(Locale.ROOT);
            if (code.length() > 40) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El código interno admite hasta 40 caracteres.");
            }
            if (tariffRepository.existsByInternalCodeAndIdNot(code, tariff.getId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "El código interno ya está en uso.");
            }
        }
        boolean usesMuseumCapacity = !seasonal && tariff.getActivity() == null;
        tariff.configureTicket(seasonal, name, code, trimToNull(request.description()),
                usesMuseumCapacity ? null : tariff.getTotalCapacity(),
                usesMuseumCapacity ? null : tariff.getMaxPerSale(), request.saleStartsOn(), request.saleEndsOn(),
                Boolean.TRUE.equals(request.includesGeneralExperiences()));
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private void validateScope(TariffRequest request, boolean seasonal) {
        if (!seasonal && request.visitorTypeId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Selecciona un tipo de visitante para la tarifa permanente.");
        }
    }

    private void validateDates(TariffRequest request) {
        if (request.validUntil() != null && request.validUntil().isBefore(request.validFrom())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El fin de vigencia debe ser igual o posterior al inicio.");
        }
    }

    private void validateOverlap(Activity activity, VisitorType visitorType, LocalDate from, LocalDate until, UUID id) {
        if (tariffRepository.existsOverlap(activity, visitorType, from, until, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya hay una tarifa activa para esta actividad y tipo de visitante en ese periodo.");
        }
    }
}
