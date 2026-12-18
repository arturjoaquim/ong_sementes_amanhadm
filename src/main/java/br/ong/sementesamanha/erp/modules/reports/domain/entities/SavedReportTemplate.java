package br.ong.sementesamanha.erp.modules.reports.domain.entities;

import br.ong.sementesamanha.erp.modules.education.domain.entities.base.Auditable;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "relatorios_salvos", schema = "sistema")
@Getter
@Setter
public class SavedReportTemplate extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nome", nullable = false, length = 120)
    private String name;

    @Column(name = "descricao", length = 255)
    private String description;

    @Column(name = "dataset_key", nullable = false, length = 50)
    private String datasetKey;

    @Column(name = "colunas_json", nullable = false, columnDefinition = "TEXT")
    private String columnsJson;

    @Column(name = "filtros_json", nullable = false, columnDefinition = "TEXT")
    private String filtersJson = "{}";

    @Column(name = "ordenacao_campo", length = 60)
    private String sortField;

    @Column(name = "ordenacao_direcao", length = 4)
    private String sortDirection = "ASC";

    @Column(name = "compartilhado", nullable = false)
    private boolean shared = false;
}
