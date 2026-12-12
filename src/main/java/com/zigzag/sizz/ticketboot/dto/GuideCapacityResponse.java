package com.zigzag.sizz.ticketboot.dto;

import java.time.LocalDate;

public record GuideCapacityResponse(LocalDate date, int current, Integer capacity, int entries, int exits) {}
