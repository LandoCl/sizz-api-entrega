package com.zigzag.sizz.admin.dto;

import java.time.LocalDate;
import java.util.List;

// Inicio del administrador: tarjetas, afluencia de la semana y actividad reciente
public record AdminDashboardResponse(
        String firstName,
        long activeExperiences,
        long newExperiencesThisMonth,
        long visitorsToday,
        long visitorsYesterday,
        long reservationsToday,
        long groupsToReceive,
        List<DayTraffic> week,
        List<RecentActivity> recentActivity
) {
    // general: boletos de taquilla y grupos no escolares; school: grupos escolares
    public record DayTraffic(LocalDate date, long general, long school) {
    }

    // type: SALE | RESERVATION | REGISTRATION; time en hora de Zacatecas (HH:mm)
    public record RecentActivity(String type, String title, String responsible, String time, String status) {
    }
}
