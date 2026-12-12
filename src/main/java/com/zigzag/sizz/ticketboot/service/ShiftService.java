package com.zigzag.sizz.ticketboot.service;

import java.time.Instant;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.zigzag.sizz.ticketboot.dto.CloseShiftRequest;
import com.zigzag.sizz.ticketboot.dto.ShiftRequest;
import com.zigzag.sizz.ticketboot.dto.ShiftResponse;
import com.zigzag.sizz.ticketboot.dto.ShiftSummaryResponse;
import com.zigzag.sizz.ticketboot.model.Shift;
import com.zigzag.sizz.ticketboot.repository.SaleRepository;
import com.zigzag.sizz.ticketboot.repository.ShiftRepository;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.user.repository.UserRepository;

@Service
public class ShiftService {

     private static final String OPEN = "OPEN";
    private static final int MAX_NOTE_LENGTH = 500;
    private static final String NOTE_SEPARATOR = " | ";

    

    private final ShiftRepository shiftRepository;
    private final SaleRepository saleRepository;
    private final UserRepository userRepository;

    public ShiftService(ShiftRepository shiftRepository,
                        SaleRepository saleRepository,
                        UserRepository userRepository) {
        this.shiftRepository = shiftRepository;
        this.saleRepository = saleRepository;
        this.userRepository = userRepository;
    }

    @Transactional
        public ShiftResponse openShift(ShiftRequest request, UUID actorId, boolean admin) {
          if (!admin && !actorId.equals(request.cashierId())) {
            throw new AccessDeniedException("Cannot open a shift for another user");
        }
         User cashier = userRepository.findByIdForUpdate(request.cashierId())
                .orElseThrow(() -> new IllegalArgumentException("Cashier not found"));

        if (shiftRepository.findByUserAndStatusForUpdate(cashier, OPEN).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cashier already has an open shift");
        }
    
        Instant now = Instant.now();
        Shift shift = new Shift(cashier, now, null, request.openingAmount(), null, OPEN, null, now);
        try {
            return ShiftResponse.fromEntity(shiftRepository.saveAndFlush(shift));
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cashier already has an open shift", exception);
        }
    }

    @Transactional(readOnly = true)
    public ShiftResponse getCurrentShift(UUID cashierId, UUID actorId, boolean admin) {
        if (!admin && !actorId.equals(cashierId)) {
            throw new AccessDeniedException("Cannot view another user's shift");
        }

        User cashier = userRepository.findById(cashierId)
                .orElseThrow(() -> new IllegalArgumentException("Cashier not found"));

        return shiftRepository.findByUserAndStatus(cashier, OPEN)
                .map(ShiftResponse::fromEntity)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No open shift"));
    }

    /** Vista previa del corte: no cierra el turno. */
    @Transactional(readOnly = true)
    public ShiftSummaryResponse getSummary(UUID shiftId, UUID actorId, boolean admin) {
        Shift shift = shiftRepository.findById(shiftId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Shift not found"));
        if (!admin && !actorId.equals(shift.getUser().getId())) {
            throw new AccessDeniedException("Cannot view another user's shift");
        }
        return buildSummary(shift);
    }

    /** Corte de caja: cierra el turno y guarda el monto contado. */
    @Transactional
    public ShiftSummaryResponse closeShift(UUID shiftId, CloseShiftRequest request, UUID actorId, boolean admin) {
        Shift shift = shiftRepository.findByIdForUpdate(shiftId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Shift not found"));
        if (!admin && !actorId.equals(shift.getUser().getId())) {
            throw new AccessDeniedException("Cannot close another user's shift");
        }

        if (!OPEN.equals(shift.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Shift is already closed");
        }

        ShiftSummaryResponse summary = buildSummary(shift);
        long difference = Math.subtractExact(request.closingAmount(), summary.expectedCash());

        String note = buildClosingNote(request.note(), difference);

        shift.close(request.closingAmount(), note, Instant.now());
        return summary;
    }

     private String buildClosingNote(String userNote, long difference) {
        if (difference == 0) {
            return userNote;
        }

        String diffText = "Diferencia de caja: " + difference;
        if (diffText.length() > MAX_NOTE_LENGTH) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cash difference does not fit in the shift note");
        }
        if (userNote == null || userNote.isBlank()) {
            return diffText;
        }

        int maxUserNoteLength = MAX_NOTE_LENGTH - NOTE_SEPARATOR.length() - diffText.length();
        if (maxUserNoteLength <= 0) {
            return diffText;
        }

        int noteCodePoints = Math.min(userNote.codePointCount(0, userNote.length()), maxUserNoteLength);
        int noteEnd = userNote.offsetByCodePoints(0, noteCodePoints);
        return userNote.substring(0, noteEnd) + NOTE_SEPARATOR + diffText;
    }


    private ShiftSummaryResponse buildSummary(Shift shift) {
        long cash = saleRepository.sumCashByShift(shift);
        long card = saleRepository.sumCardByShift(shift);

        return new ShiftSummaryResponse(
                shift.getId(),
                shift.getOpeningAmount(),
                cash,
                card,
                Math.addExact(cash, card),
                saleRepository.countByShiftAndStatus(shift, "COMPLETED"),
                saleRepository.countByShiftAndStatus(shift, "CANCELLED"),
                Math.addExact(shift.getOpeningAmount(), cash)
        );
    }
}
