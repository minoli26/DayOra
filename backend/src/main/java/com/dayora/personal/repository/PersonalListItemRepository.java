package com.dayora.personal.repository;

import com.dayora.personal.domain.PersonalListItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PersonalListItemRepository extends JpaRepository<PersonalListItem, UUID> {

    Optional<PersonalListItem> findByIdAndListIdAndUserId(UUID id, UUID listId, UUID userId);

    List<PersonalListItem> findByListIdAndUserIdOrderByDoneAscCreatedAtAsc(UUID listId, UUID userId);

    List<PersonalListItem> findByListIdAndUserIdAndDoneTrue(UUID listId, UUID userId);

    /** [listId, total, open] per list of the user, for the counts on the list cards. */
    @Query("select i.listId, count(i), sum(case when i.done = false then 1 else 0 end) "
            + "from PersonalListItem i where i.userId = :userId group by i.listId")
    List<Object[]> countsByList(UUID userId);
}
