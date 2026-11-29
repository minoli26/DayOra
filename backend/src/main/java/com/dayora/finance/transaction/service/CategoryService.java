package com.dayora.finance.transaction.service;

import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.ConflictException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.finance.transaction.domain.Category;
import com.dayora.finance.transaction.dto.TransactionDtos.CategoryDto;
import com.dayora.finance.transaction.dto.TransactionDtos.CategoryRequest;
import com.dayora.finance.transaction.dto.TransactionDtos.CategoryUpdateRequest;
import com.dayora.finance.transaction.repository.CategoryRepository;
import com.dayora.finance.transaction.repository.FavouriteRepository;
import com.dayora.finance.transaction.repository.TransactionRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Default and custom categories (E02-03, E02-04). Also answers category questions for other features. */
@Service
public class CategoryService {

    private final CategoryRepository categories;
    private final TransactionRepository transactions;
    private final FavouriteRepository favourites;

    public CategoryService(CategoryRepository categories, TransactionRepository transactions,
                           FavouriteRepository favourites) {
        this.categories = categories;
        this.transactions = transactions;
        this.favourites = favourites;
    }

    @Transactional
    public void createDefaults(UUID userId) {
        int order = 0;
        for (DefaultCategories.Node node : DefaultCategories.TREE) {
            Category parent = newCategory(userId, null, node.name(), node.icon(), node.color(), order++);
            parent.setSystem(true);
            categories.save(parent);
            int childOrder = 0;
            for (String child : node.children()) {
                Category c = newCategory(userId, parent.getId(), child, node.icon(), node.color(), childOrder++);
                c.setSystem(true);
                categories.save(c);
            }
        }
    }

    @Transactional(readOnly = true)
    public List<CategoryDto> tree(UUID userId, boolean includeHidden) {
        List<Category> all = categories.findByUserIdOrderBySortOrderAscNameAsc(userId).stream()
                .filter(c -> includeHidden || !c.isHidden())
                .toList();
        Map<UUID, List<Category>> byParent = all.stream().filter(c -> c.getParentId() != null)
                .collect(Collectors.groupingBy(Category::getParentId));
        return all.stream().filter(c -> c.getParentId() == null)
                .map(p -> toDto(p, byParent.getOrDefault(p.getId(), List.of()).stream()
                        .map(c -> toDto(c, List.of())).toList()))
                .toList();
    }

    @Transactional
    public CategoryDto create(UUID userId, CategoryRequest req) {
        String icon = req.icon();
        String color = req.color();
        int order = 100;
        if (req.parentId() != null) {
            Category parent = get(userId, req.parentId());
            if (parent.getParentId() != null) {
                throw new BadRequestException("CATEGORY_TOO_DEEP", "Sub-categories cannot have sub-categories");
            }
            icon = icon == null ? parent.getIcon() : icon;
            color = color == null ? parent.getColor() : color;
        }
        Category c = newCategory(userId, req.parentId(), req.name().trim(), icon == null ? "circle" : icon,
                color == null ? "#64748b" : color, order);
        try {
            categories.saveAndFlush(c);
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("CATEGORY_EXISTS", "A category with this name already exists here");
        }
        return toDto(c, List.of());
    }

    @Transactional
    public CategoryDto update(UUID userId, UUID id, CategoryUpdateRequest req) {
        Category c = get(userId, id);
        if (req.name() != null) c.setName(req.name().trim());
        if (req.icon() != null) c.setIcon(req.icon());
        if (req.color() != null) c.setColor(req.color());
        if (req.hidden() != null) c.setHidden(req.hidden());
        try {
            categories.flush();
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("CATEGORY_EXISTS", "A category with this name already exists here");
        }
        return toDto(c, List.of());
    }

    /** A category with transactions cannot be deleted - it must be hidden instead (keeps history correct). */
    @Transactional
    public void delete(UUID userId, UUID id) {
        Category c = get(userId, id);
        Set<UUID> ids = descendantIds(userId, id);
        if (transactions.existsByUserIdAndCategoryIdIn(userId, ids)) {
            throw new ConflictException("CATEGORY_IN_USE",
                    "This category has transactions. Hide it instead of deleting it.");
        }
        favourites.findByUserIdOrderByUseCountDescLabelAsc(userId).stream()
                .filter(f -> ids.contains(f.getCategoryId()))
                .forEach(favourites::delete);
        categories.delete(c);
    }

    @Transactional(readOnly = true)
    public Category get(UUID userId, UUID id) {
        return categories.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Category"));
    }

    /** The category itself plus its sub-categories. */
    @Transactional(readOnly = true)
    public Set<UUID> descendantIds(UUID userId, UUID categoryId) {
        Set<UUID> ids = new HashSet<>();
        ids.add(categoryId);
        categories.findByUserIdAndParentId(userId, categoryId).forEach(c -> ids.add(c.getId()));
        return ids;
    }

    @Transactional(readOnly = true)
    public boolean hasChildren(UUID userId, UUID categoryId) {
        return categories.existsByUserIdAndParentId(userId, categoryId);
    }

    @Transactional(readOnly = true)
    public Map<UUID, Category> all(UUID userId) {
        return categories.findByUserIdOrderBySortOrderAscNameAsc(userId).stream()
                .collect(Collectors.toMap(Category::getId, Function.identity()));
    }

    /** Top-level categories in display order (for reports and budgets). */
    @Transactional(readOnly = true)
    public List<Category> topLevel(UUID userId) {
        List<Category> list = new ArrayList<>(categories.findByUserIdOrderBySortOrderAscNameAsc(userId).stream()
                .filter(c -> c.getParentId() == null).toList());
        list.sort(Comparator.comparingInt(Category::getSortOrder).thenComparing(Category::getName));
        return list;
    }

    /** Maps any category id to its top-level category id. */
    public static UUID topLevelId(Map<UUID, Category> all, UUID categoryId) {
        Category c = all.get(categoryId);
        if (c == null) {
            return categoryId;
        }
        return c.getParentId() == null ? c.getId() : c.getParentId();
    }

    private static Category newCategory(UUID userId, UUID parentId, String name, String icon, String color,
                                        int order) {
        Category c = new Category();
        c.setUserId(userId);
        c.setParentId(parentId);
        c.setName(name);
        c.setIcon(icon);
        c.setColor(color);
        c.setSortOrder(order);
        return c;
    }

    private static CategoryDto toDto(Category c, List<CategoryDto> children) {
        return new CategoryDto(c.getId(), c.getParentId(), c.getName(), c.getIcon(), c.getColor(), c.isHidden(),
                c.isSystem(), children);
    }
}
