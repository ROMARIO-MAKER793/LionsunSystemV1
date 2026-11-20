package com.lionsun.operaciones.service;

import com.lionsun.operaciones.dto.ResumenAdministrativoResponse;
import java.time.LocalDate;

public interface ResumenAdministrativoService {
    ResumenAdministrativoResponse obtener(LocalDate desde, LocalDate hasta);
}
