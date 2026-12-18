package com.dayora.personal.service;

import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.personal.domain.PersonalList;
import com.dayora.personal.domain.PersonalListItem;
import com.dayora.personal.repository.PersonalListItemRepository;
import com.dayora.personal.repository.PersonalListRepository;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The user's own lists in the Personal area (books to read, packing list...), each with tickable items. */
@Service
public class PersonalListService {

    /** Keeps the sidebar readable. */
    static final int MAX_LISTS = 20;

    private final PersonalListRepository lists;
    private final PersonalListItemRepository items;

    public PersonalListService(PersonalListRepository lists, PersonalListItemRepository items) {
        this.lists = lists;
        this.items = items;
    }

    public record ListRequest(@NotBlank @Size(max = 60) String name,
                              @Pattern(regexp = "^[a-z-]{1,30}$", message = "unknown icon") String icon) {
    }

    public record ItemRequest(@Size(min = 1, max = 200) String text, @Size(max = 500) String note, Boolean done) {
    }

    public record ListDto(UUID id, String name, String icon, long itemCount, long openCount) {
    }

    public record ItemDto(UUID id, UUID listId, String text, String note, boolean done) {
    }

    @Transactional(readOnly = true)
    public List<ListDto> all(UUID userId) {
        Map<UUID, long[]> counts = new HashMap<>();
        for (Object[] row : items.countsByList(userId)) {
            counts.put((UUID) row[0], new long[] {((Number) row[1]).longValue(), ((Number) row[2]).longValue()});
        }
        return lists.findByUserIdOrderByCreatedAtAsc(userId).stream()
                .map(l -> dto(l, counts.getOrDefault(l.getId(), new long[] {0, 0})))
                .toList();
    }

    @Transactional(readOnly = true)
    public ListDto get(UUID userId, UUID id) {
        PersonalList l = require(userId, id);
        List<PersonalListItem> all = items.findByListIdAndUserIdOrderByDoneAscCreatedAtAsc(id, userId);
        return dto(l, new long[] {all.size(), all.stream().filter(i -> !i.isDone()).count()});
    }

    @Transactional
    public ListDto create(UUID userId, ListRequest req) {
        if (lists.countByUserId(userId) >= MAX_LISTS) {
            throw new BadRequestException("TOO_MANY_LISTS", "You can have up to " + MAX_LISTS + " lists.");
        }
        PersonalList l = new PersonalList();
        l.setUserId(userId);
        apply(l, req);
        return dto(lists.save(l), new long[] {0, 0});
    }

    @Transactional
    public ListDto update(UUID userId, UUID id, ListRequest req) {
        PersonalList l = require(userId, id);
        apply(l, req);
        return get(userId, l.getId());
    }

    /** Deletes the list and everything on it. */
    @Transactional
    public void delete(UUID userId, UUID id) {
        lists.delete(require(userId, id));
    }

    @Transactional(readOnly = true)
    public List<ItemDto> items(UUID userId, UUID listId) {
        require(userId, listId);
        return items.findByListIdAndUserIdOrderByDoneAscCreatedAtAsc(listId, userId).stream().map(PersonalListService::dto).toList();
    }

    @Transactional
    public ItemDto addItem(UUID userId, UUID listId, ItemRequest req) {
        require(userId, listId);
        if (req.text() == null || req.text().isBlank()) {
            throw new BadRequestException("TEXT_REQUIRED", "Write something to add.");
        }
        PersonalListItem i = new PersonalListItem();
        i.setUserId(userId);
        i.setListId(listId);
        i.setText(req.text().trim());
        i.setNote(blankToNull(req.note()));
        i.setDone(Boolean.TRUE.equals(req.done()));
        return dto(items.save(i));
    }

    /** Null fields are left unchanged, so ticking an item only sends {"done": true}. */
    @Transactional
    public ItemDto updateItem(UUID userId, UUID listId, UUID itemId, ItemRequest req) {
        PersonalListItem i = requireItem(userId, listId, itemId);
        if (req.text() != null) {
            if (req.text().isBlank()) throw new BadRequestException("TEXT_REQUIRED", "Write something to add.");
            i.setText(req.text().trim());
        }
        if (req.note() != null) i.setNote(blankToNull(req.note()));
        if (req.done() != null) i.setDone(req.done());
        return dto(i);
    }

    @Transactional
    public void deleteItem(UUID userId, UUID listId, UUID itemId) {
        items.delete(requireItem(userId, listId, itemId));
    }

    /** Removes the ticked items. */
    @Transactional
    public void clearDone(UUID userId, UUID listId) {
        require(userId, listId);
        items.deleteAll(items.findByListIdAndUserIdAndDoneTrue(listId, userId));
    }

    private static void apply(PersonalList l, ListRequest req) {
        l.setName(req.name().trim());
        l.setIcon(req.icon() == null ? "list" : req.icon());
    }

    private PersonalList require(UUID userId, UUID id) {
        return lists.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("List"));
    }

    private PersonalListItem requireItem(UUID userId, UUID listId, UUID itemId) {
        return items.findByIdAndListIdAndUserId(itemId, listId, userId).orElseThrow(() -> new NotFoundException("List item"));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static ListDto dto(PersonalList l, long[] counts) {
        return new ListDto(l.getId(), l.getName(), l.getIcon(), counts[0], counts[1]);
    }

    private static ItemDto dto(PersonalListItem i) {
        return new ItemDto(i.getId(), i.getListId(), i.getText(), i.getNote(), i.isDone());
    }
}
