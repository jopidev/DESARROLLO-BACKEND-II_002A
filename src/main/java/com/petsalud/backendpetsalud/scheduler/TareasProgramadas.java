package com.petsalud.backendpetsalud.scheduler;

import com.petsalud.backendpetsalud.service.InventarioService;
import com.petsalud.backendpetsalud.service.RecordatorioService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Procesos automaticos del backend. Se desactivan con petsalud.tareas.habilitadas=false
 * (por ejemplo en las pruebas, donde se invocan los servicios directamente).
 */
@Component
@EnableScheduling
@ConditionalOnProperty(name = "petsalud.tareas.habilitadas", havingValue = "true", matchIfMissing = true)
public class TareasProgramadas {

    private static final Logger log = LoggerFactory.getLogger(TareasProgramadas.class);

    private final RecordatorioService recordatorioService;
    private final InventarioService inventarioService;

    public TareasProgramadas(RecordatorioService recordatorioService, InventarioService inventarioService) {
        this.recordatorioService = recordatorioService;
        this.inventarioService = inventarioService;
    }

    /** Todos los dias a las 08:00 (hora de Chile): recordatorios de citas, vacunas y controles. */
    @Scheduled(cron = "${petsalud.tareas.recordatorios-cron:0 0 8 * * *}", zone = "America/Santiago")
    public void enviarRecordatorios() {
        recordatorioService.generarRecordatorios();
    }

    /** Cada hora: revisa el stock de todas las sucursales y genera pedidos de reposicion. */
    @Scheduled(cron = "${petsalud.tareas.stock-cron:0 0 * * * *}", zone = "America/Santiago")
    public void revisarStock() {
        int pedidos = inventarioService.revisarStockCritico();
        if (pedidos > 0) {
            log.info("Revision de stock: {} pedidos automaticos generados", pedidos);
        }
    }
}
