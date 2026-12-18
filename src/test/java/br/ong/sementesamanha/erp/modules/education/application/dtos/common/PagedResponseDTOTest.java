package br.ong.sementesamanha.erp.modules.education.application.dtos.common;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PagedResponseDTOTest {

    @Test
    void toPageRequestShouldClampNegativePageAndOversizedSize() {
        var req = PagedResponseDTO.toPageRequest(-3, 500);
        assertEquals(0, req.getPageNumber());
        assertEquals(PagedResponseDTO.MAX_PAGE_SIZE, req.getPageSize());

        var minReq = PagedResponseDTO.toPageRequest(2, 0);
        assertEquals(2, minReq.getPageNumber());
        assertEquals(1, minReq.getPageSize());
    }

    @Test
    void fromShouldMapSpringPageMetadata() {
        var page = new PageImpl<>(List.of("a", "b"), PageRequest.of(1, 2), 5);
        var dto = PagedResponseDTO.from(page);

        assertEquals(List.of("a", "b"), dto.content());
        assertEquals(1, dto.page());
        assertEquals(2, dto.size());
        assertEquals(5L, dto.totalElements());
        assertEquals(3, dto.totalPages());
    }
}
