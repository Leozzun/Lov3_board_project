package web.mvc.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import web.mvc.domain.TasteTag;

import java.util.List;

public interface TasteTagRepository extends JpaRepository<TasteTag, Long> {

    List<TasteTag> findAllByOrderBySortOrderAsc();

    List<TasteTag> findByActiveTrueOrderBySortOrderAsc();

    boolean existsByName(String name);

    boolean existsByNameAndTagIdNot(String name, Long tagId);

    @Query("SELECT COALESCE(MAX(t.sortOrder), 0) FROM TasteTag t")
    int findMaxSortOrder();
}
