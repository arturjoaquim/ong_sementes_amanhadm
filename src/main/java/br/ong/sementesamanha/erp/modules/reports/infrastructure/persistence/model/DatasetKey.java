package br.ong.sementesamanha.erp.modules.reports.infrastructure.persistence.model;

public enum DatasetKey {
    STUDENTS,
    WORKSHOPS,
    ATTENDANCE,
    EMPLOYEES,
    FAMILIES;

    public String key() {
        return name();
    }
}
