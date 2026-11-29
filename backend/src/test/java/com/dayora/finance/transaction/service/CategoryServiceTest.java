package com.dayora.finance.transaction.service;

import com.dayora.finance.transaction.domain.Category;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** E02-03: default tree content and top-level mapping used by reports and budgets. */
class CategoryServiceTest {

    @Test
    void defaultTreeMatchesTheProposal() {
        assertThat(DefaultCategories.TREE).extracting(DefaultCategories.Node::name).containsExactly(
                "Boarding / Rent", "Food", "Transport", "Stationery & Printing", "Education Fees",
                "Personal Care & Cosmetics", "Mobile & Internet", "Shopping", "Entertainment", "Health", "Gifts",
                "Others");
        assertThat(DefaultCategories.TREE.get(1).children()).containsExactly(
                "Breakfast", "Lunch", "Dinner", "Lunch-out", "Dinner-out", "Tea time & snacks");
        assertThat(DefaultCategories.TREE.get(2).children()).contains("Bus", "Train", "Fuel");
        assertThat(DefaultCategories.TREE).allSatisfy(n -> {
            assertThat(n.icon()).isNotBlank();
            assertThat(n.color()).matches("^#[0-9a-f]{6}$");
        });
    }

    @Test
    void topLevelIdMapsSubCategoryToParent() {
        Category food = category(null);
        Category lunch = category(food.getId());
        Map<UUID, Category> all = Map.of(food.getId(), food, lunch.getId(), lunch);

        assertThat(CategoryService.topLevelId(all, lunch.getId())).isEqualTo(food.getId());
        assertThat(CategoryService.topLevelId(all, food.getId())).isEqualTo(food.getId());
        UUID unknown = UUID.randomUUID();
        assertThat(CategoryService.topLevelId(all, unknown)).isEqualTo(unknown);
    }

    private static Category category(UUID parent) {
        Category c = new Category();
        ReflectionTestUtils.setField(c, "id", UUID.randomUUID());
        c.setParentId(parent);
        c.setName("x");
        return c;
    }
}
