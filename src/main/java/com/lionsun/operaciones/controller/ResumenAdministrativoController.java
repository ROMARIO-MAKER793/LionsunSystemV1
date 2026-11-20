package com.lionsun.operaciones.controller;

import com.lionsun.operaciones.dto.ResumenAdministrativoResponse;
import com.lionsun.operaciones.service.ResumenAdministrativoService;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class ResumenAdministrativoController {
    private final ResumenAdministrativoService service;

    @GetMapping("/api/admin/reportes/resumen")
    public ResumenAdministrativoResponse obtener(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return service.obtener(desde, hasta);
    }
}
