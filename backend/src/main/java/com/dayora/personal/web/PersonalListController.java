package com.dayora.personal.web;

import com.dayora.common.security.CurrentUser;
import com.dayora.personal.service.PersonalListService;
import com.dayora.personal.service.PersonalListService.ItemDto;
import com.dayora.personal.service.PersonalListService.ItemRequest;
import com.dayora.personal.service.PersonalListService.ListDto;
import com.dayora.personal.service.PersonalListService.ListRequest;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "Personal lists")
@RestController
@RequestMapping("/api/lists")
public class PersonalListController {

    private final PersonalListService lists;

    public PersonalListController(PersonalListService lists) {
        this.lists = lists;
    }

    @GetMapping
    public List<ListDto> all() {
        return lists.all(CurrentUser.id());
    }

    @GetMapping("/{id}")
    public ListDto get(@PathVariable UUID id) {
        return lists.get(CurrentUser.id(), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ListDto create(@Valid @RequestBody ListRequest req) {
        return lists.create(CurrentUser.id(), req);
    }

    @PutMapping("/{id}")
    public ListDto update(@PathVariable UUID id, @Valid @RequestBody ListRequest req) {
        return lists.update(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        lists.delete(CurrentUser.id(), id);
    }

    @GetMapping("/{id}/items")
    public List<ItemDto> items(@PathVariable UUID id) {
        return lists.items(CurrentUser.id(), id);
    }

    @PostMapping("/{id}/items")
    @ResponseStatus(HttpStatus.CREATED)
    public ItemDto addItem(@PathVariable UUID id, @Valid @RequestBody ItemRequest req) {
        return lists.addItem(CurrentUser.id(), id, req);
    }

    @PutMapping("/{id}/items/{itemId}")
    public ItemDto updateItem(@PathVariable UUID id, @PathVariable UUID itemId, @Valid @RequestBody ItemRequest req) {
        return lists.updateItem(CurrentUser.id(), id, itemId, req);
    }

    @DeleteMapping("/{id}/items/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteItem(@PathVariable UUID id, @PathVariable UUID itemId) {
        lists.deleteItem(CurrentUser.id(), id, itemId);
    }

    @DeleteMapping("/{id}/items/done")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clearDone(@PathVariable UUID id) {
        lists.clearDone(CurrentUser.id(), id);
    }
}
