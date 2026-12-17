package br.ong.sementesamanha.erp.modules.reports.application.services;

import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.SaveReportTemplateRequestDTO;
import br.ong.sementesamanha.erp.modules.reports.application.dtos.ReportDtos.SavedReportTemplateDTO;
import br.ong.sementesamanha.erp.modules.reports.domain.entities.SavedReportTemplate;
import br.ong.sementesamanha.erp.modules.reports.infraestructure.repositories.SavedReportTemplateRepository;
import br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.ReportCatalog;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;

@Service
public class ReportTemplateService {

    private final SavedReportTemplateRepository repository;
    private final ReportCatalog catalog;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ReportTemplateService(
            SavedReportTemplateRepository repository,
            ReportCatalog catalog
    ) {
        this.repository = repository;
        this.catalog = catalog;
    }

    @Transactional(readOnly = true)
    public List<SavedReportTemplateDTO> listVisibleForUser(Long userId) {
        return repository.findVisibleForUser(userId).stream()
                .map(t -> toDto(t, userId))
                .toList();
    }

    @Transactional
    public SavedReportTemplateDTO create(SaveReportTemplateRequestDTO request, Long userId) {
        validateRequest(request);
        SavedReportTemplate entity = new SavedReportTemplate();
        applyFields(entity, request);
        SavedReportTemplate saved = repository.save(entity);
        return toDto(saved, userId);
    }

    @Transactional
    public SavedReportTemplateDTO update(Long id, SaveReportTemplateRequestDTO request, Long userId) {
        validateRequest(request);
        SavedReportTemplate entity = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Modelo de relatório não encontrado: " + id));
        if (!userId.equals(entity.getCreatedBy())) {
            throw new AccessDeniedException("Apenas o criador pode editar este modelo de relatório.");
        }
        applyFields(entity, request);
        return toDto(repository.save(entity), userId);
    }

    @Transactional
    public void delete(Long id, Long userId) {
        SavedReportTemplate entity = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Modelo de relatório não encontrado: " + id));
        if (!userId.equals(entity.getCreatedBy())) {
            throw new AccessDeniedException("Apenas o criador pode excluir este modelo de relatório.");
        }
        repository.delete(entity);
    }

    private void validateRequest(SaveReportTemplateRequestDTO request) {
        if (request.name() == null || request.name().isBlank()) {
            throw new IllegalArgumentException("Nome do modelo é obrigatório.");
        }
        var dataset = catalog.getDataset(request.datasetKey());
        if (request.columns() == null || request.columns().isEmpty()) {
            throw new IllegalArgumentException("Selecione ao menos uma coluna.");
        }
        for (String col : request.columns()) {
            if (!dataset.columns().containsKey(col)) {
                throw new IllegalArgumentException("Coluna inválida no modelo: " + col);
            }
        }
    }

    private void applyFields(SavedReportTemplate entity, SaveReportTemplateRequestDTO request) {
        entity.setName(request.name().trim());
        entity.setDescription(request.description() != null ? request.description().trim() : null);
        entity.setDatasetKey(request.datasetKey());
        entity.setColumnsJson(writeJson(request.columns()));
        entity.setFiltersJson(writeJson(request.filters() != null ? request.filters() : Collections.emptyMap()));
        entity.setSortField(request.sortField());
        entity.setSortDirection("DESC".equalsIgnoreCase(request.sortDirection()) ? "DESC" : "ASC");
        entity.setShared(request.shared());
    }

    private SavedReportTemplateDTO toDto(SavedReportTemplate entity, Long currentUserId) {
        List<String> columns = readJson(entity.getColumnsJson(), new TypeReference<>() {}, List.of());
        Map<String, Object> filters = readJson(entity.getFiltersJson(), new TypeReference<>() {}, Map.of());
        return new SavedReportTemplateDTO(
                entity.getId(),
                entity.getName(),
                entity.getDescription(),
                entity.getDatasetKey(),
                columns,
                filters,
                entity.getSortField(),
                entity.getSortDirection(),
                entity.isShared(),
                currentUserId.equals(entity.getCreatedBy())
        );
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Erro ao serializar configuração do relatório", e);
        }
    }

    private <T> T readJson(String json, TypeReference<T> typeRef, T fallback) {
        if (json == null || json.isBlank()) {
            return fallback;
        }
        try {
            return objectMapper.readValue(json, typeRef);
        } catch (JsonProcessingException e) {
            return fallback;
        }
    }
}
