package com.zigzag.sizz.controller;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HomeController {

	@GetMapping("/")
	public Map<String, String> welcome() {
		return Map.of("message", "Bienvenido a SIZZ!");
	}

	@GetMapping("/api")
	public Map<String, String> apiWelcome() {
		return Map.of(
				"message", "Bienvenido a SIZZ, por favor autentifíquese y envíe un servicio válido para empezar",
				"version", "0.1");
	}
}
