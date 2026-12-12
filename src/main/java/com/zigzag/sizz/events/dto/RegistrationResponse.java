package com.zigzag.sizz.events.dto;

// emailSent: la inscripción se guarda aunque el correo falle; así la pantalla no pone un correo que no salio
public record RegistrationResponse(String folio, String eventTitle, String email, boolean emailSent) {
}