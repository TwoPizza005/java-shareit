package ru.practicum.shareit.item;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import ru.practicum.shareit.item.model.Item;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ItemRepository extends JpaRepository<Item, Long> {
    @Override
    Optional<Item> findById(Long id);

    List<Item> findAllByOwnerOrderByIdAsc(Long owner);

    @Query("SELECT i FROM Item i WHERE i.available = TRUE "
            + "AND (LOWER(i.name) LIKE LOWER(CONCAT('%', :text, '%')) "
            + "OR LOWER(i.description) LIKE LOWER(CONCAT('%', :text, '%'))) "
            + "ORDER BY i.id ASC")
    List<Item> search(@Param("text") String text);

    boolean existsByOwner(Long owner);

    List<Item> findAllByRequestId(Long requestId);

    List<Item> findAllByRequestIdIn(Collection<Long> requestIds);
}
