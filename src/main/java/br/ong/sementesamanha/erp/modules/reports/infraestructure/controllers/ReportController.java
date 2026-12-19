package br.ong.sementesamanha.erp.modules.reports.infraestructure.controllers;

import br.ong.sementesamanha.erp.modules.education.infraestructure.security.UserDetailsImpl;
import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.ReportMetadataDTO;
import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.ReportPreviewResponseDTO;
import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.ReportQueryRequestDTO;
import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.SaveReportTemplateRequestDTO;
import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.SavedReportTemplateDTO;
import br.ong.sementesamanha.erp.modules.reports.application.services.ReportPermissionPolicy;
import br.ong.sementesamanha.erp.modules.reports.application.services.ReportQueryService;
import br.ong.sementesamanha.erp.modules.reports.application.services.ReportTemplateService;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.ReportCatalog;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model.DatasetDefinition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.BufferedWriter;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/reports")
public class ReportController {

    private final ReportCatalog catalog;
    private final ReportQueryService queryService;
    private final ReportTemplateService templateService;

    public ReportController(
            ReportCatalog catalog,
            ReportQueryService queryService,
            ReportTemplateService templateService
    ) {
        this.catalog = catalog;
        this.queryService = queryService;
        this.templateService = templateService;
    }

    @GetMapping("/metadata")
    @PreAuthorize("hasRole('VISUALIZAR_RELATORIOS')")
    public ResponseEntity<ReportMetadataDTO> getMetadata() {
        return ResponseEntity.ok(catalog.getMetadata());
    }

    @PostMapping("/preview")
    @PreAuthorize("hasRole('VISUALIZAR_RELATORIOS')")
    public ResponseEntity<ReportPreviewResponseDTO> preview(@RequestBody ReportQueryRequestDTO request) {
        return ResponseEntity.ok(queryService.preview(request));
    }

    @PostMapping("/export")
    @PreAuthorize("hasRole('VISUALIZAR_RELATORIOS')")
    public ResponseEntity<StreamingResponseBody> export(
            @RequestBody ReportQueryRequestDTO request,
            @RequestParam(defaultValue = "csv") String format,
            @AuthenticationPrincipal UserDetailsImpl principal
    ) {
        if (!"csv".equalsIgnoreCase(format)) {
            throw new IllegalArgumentException("Formato de exportação não suportado: " + format);
        }
        // Valida dataset/colunas/filtros/permissoes antes de iniciar o stream HTTP
        DatasetDefinition dataset = catalog.getDataset(request.datasetKey());
        ReportPermissionPolicy.assertCanAccessDataset(dataset.datasetKey());
        ReportPermissionPolicy.assertColumnsAllowed(dataset.datasetKey(), request.columns());
        ReportPermissionPolicy.assertFiltersAllowed(dataset.datasetKey(), request.filters());

        Long userId = principal != null ? principal.getId() : null;
        String safeDataset = request.datasetKey().toLowerCase(Locale.ROOT);
        String filename = "relatorio-" + safeDataset + "-" + LocalDate.now() + ".csv";

        StreamingResponseBody body = outputStream -> {
            BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(outputStream, StandardCharsets.UTF_8));
            queryService.exportCsv(request, writer, userId);
        };

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(body);
    }

    @GetMapping("/templates")
    @PreAuthorize("hasAnyRole('VISUALIZAR_RELATORIOS', 'GERENCIAR_MODELOS_RELATORIOS')")
    public ResponseEntity<List<SavedReportTemplateDTO>> listTemplates(
            @AuthenticationPrincipal UserDetailsImpl principal
    ) {
        return ResponseEntity.ok(templateService.listVisibleForUser(principal.getId()));
    }

    @PostMapping("/templates")
    @PreAuthorize("hasRole('GERENCIAR_MODELOS_RELATORIOS')")
    public ResponseEntity<SavedReportTemplateDTO> createTemplate(
            @RequestBody SaveReportTemplateRequestDTO request,
            @AuthenticationPrincipal UserDetailsImpl principal
    ) {
        return ResponseEntity.ok(templateService.create(request, principal.getId()));
    }

    @PutMapping("/templates/{id}")
    @PreAuthorize("hasRole('GERENCIAR_MODELOS_RELATORIOS')")
    public ResponseEntity<SavedReportTemplateDTO> updateTemplate(
            @PathVariable Long id,
            @RequestBody SaveReportTemplateRequestDTO request,
            @AuthenticationPrincipal UserDetailsImpl principal
    ) {
        return ResponseEntity.ok(templateService.update(id, request, principal.getId()));
    }

    @DeleteMapping("/templates/{id}")
    @PreAuthorize("hasRole('GERENCIAR_MODELOS_RELATORIOS')")
    public ResponseEntity<Void> deleteTemplate(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetailsImpl principal
    ) {
        templateService.delete(id, principal.getId());
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> handleIllegalArgument(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(ex.getMessage());
    }
}
