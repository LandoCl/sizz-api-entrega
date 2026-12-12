package com.zigzag.sizz.events.dto;

import java.util.List;


// versionId es null si el evento todavía no tiene formulario
public record EventFormResponse(List<EventFormField> fields) {
}