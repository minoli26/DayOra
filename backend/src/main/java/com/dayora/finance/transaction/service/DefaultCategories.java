package com.dayora.finance.transaction.service;

import java.util.List;

/**
 * The ready-made category tree for students and workers living away from home (E02-03, proposal 6.1).
 * Icons are lucide icon names used by the frontend.
 */
public final class DefaultCategories {

    private DefaultCategories() {
    }

    public record Node(String name, String icon, String color, List<String> children) {
    }

    public static final List<Node> TREE = List.of(
            new Node("Boarding / Rent", "home", "#6366f1", List.of("Rent", "Electricity", "Water")),
            new Node("Food", "utensils", "#f97316",
                    List.of("Breakfast", "Lunch", "Dinner", "Lunch-out", "Dinner-out", "Tea time & snacks")),
            new Node("Transport", "bus", "#0ea5e9",
                    List.of("Bus", "Train", "Ride-hailing (PickMe / Uber)", "Fuel")),
            new Node("Stationery & Printing", "printer", "#8b5cf6", List.of()),
            new Node("Education Fees", "graduation-cap", "#2563eb", List.of()),
            new Node("Personal Care & Cosmetics", "sparkles", "#ec4899", List.of()),
            new Node("Mobile & Internet", "smartphone", "#14b8a6", List.of()),
            new Node("Shopping", "shopping-bag", "#f59e0b", List.of()),
            new Node("Entertainment", "film", "#a855f7", List.of()),
            new Node("Health", "heart-pulse", "#ef4444", List.of()),
            new Node("Gifts", "gift", "#e11d48", List.of()),
            new Node("Others", "circle-ellipsis", "#64748b", List.of()));
}
