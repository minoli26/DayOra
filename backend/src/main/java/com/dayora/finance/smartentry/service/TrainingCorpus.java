package com.dayora.finance.smartentry.service;

import java.util.List;

/**
 * Built-in examples so a brand-new account still gets sensible suggestions (E08-03). Each entry is
 * "Parent>Child|text" or "Parent|text", matched by name against the user's own categories.
 */
final class TrainingCorpus {

    static final List<String> EXAMPLES = List.of(
            "Food>Breakfast|breakfast", "Food>Breakfast|morning hoppers", "Food>Breakfast|string hoppers breakfast",
            "Food>Breakfast|bread and eggs", "Food>Breakfast|milk rice kiribath", "Food>Breakfast|pol roti morning",
            "Food>Lunch|lunch", "Food>Lunch|rice and curry", "Food>Lunch|lunch packet", "Food>Lunch|canteen lunch",
            "Food>Lunch|rice packet", "Food>Lunch|campus canteen meal", "Food>Lunch|lunch box", "Food>Lunch|lunch at canteen",
            "Food>Dinner|dinner", "Food>Dinner|kottu dinner", "Food>Dinner|night meal", "Food>Dinner|fried rice dinner", "Food>Dinner|dinner parcel",
            "Food>Lunch-out|lunch out with friends", "Food>Lunch-out|restaurant", "Food>Lunch-out|kfc",
            "Food>Lunch-out|pizza hut", "Food>Lunch-out|burger king",
            "Food>Dinner-out|dinner out", "Food>Dinner-out|restaurant night", "Food>Dinner-out|birthday treat",
            "Food>Dinner-out|dominos pizza night", "Food>Dinner-out|buffet",
            "Food>Tea time & snacks|tea", "Food>Tea time & snacks|coffee", "Food>Tea time & snacks|short eats",
            "Food>Tea time & snacks|snacks", "Food>Tea time & snacks|biscuits", "Food>Tea time & snacks|ice cream",
            "Food>Tea time & snacks|plain tea and cake", "Food>Tea time & snacks|juice", "Food>Tea time & snacks|rolls and patties",
            "Food>Tea time & snacks|vadai", "Food>Tea time & snacks|chocolate",
            "Transport>Bus|bus", "Transport>Bus|bus fare", "Transport>Bus|bus ticket", "Transport>Bus|ctb bus",
            "Transport>Bus|bus to campus", "Transport>Bus|highway bus",
            "Transport>Train|train", "Transport>Train|train ticket", "Transport>Train|season ticket",
            "Transport>Train|railway", "Transport>Train|train to kandy",
            "Transport>Ride-hailing (PickMe / Uber)|pickme", "Transport>Ride-hailing (PickMe / Uber)|uber",
            "Transport>Ride-hailing (PickMe / Uber)|tuk tuk", "Transport>Ride-hailing (PickMe / Uber)|three wheeler",
            "Transport>Ride-hailing (PickMe / Uber)|taxi", "Transport>Ride-hailing (PickMe / Uber)|pickme ride home",
            "Transport>Fuel|petrol", "Transport>Fuel|fuel", "Transport>Fuel|diesel", "Transport>Fuel|fuel for bike",
            "Transport>Fuel|ceypetco filling station",
            "Boarding / Rent>Rent|rent", "Boarding / Rent>Rent|boarding fee", "Boarding / Rent>Rent|monthly boarding",
            "Boarding / Rent>Rent|hostel fee", "Boarding / Rent>Rent|annex rent",
            "Boarding / Rent>Electricity|electricity bill", "Boarding / Rent>Electricity|ceb bill", "Boarding / Rent>Electricity|light bill",
            "Boarding / Rent>Water|water bill", "Boarding / Rent>Water|water board",
            "Stationery & Printing|printouts", "Stationery & Printing|printing", "Stationery & Printing|photocopy",
            "Stationery & Printing|pens", "Stationery & Printing|books", "Stationery & Printing|notebook",
            "Stationery & Printing|binding", "Stationery & Printing|tute copies", "Stationery & Printing|lab sheet print",
            "Stationery & Printing|stationery",
            "Education Fees|course fee", "Education Fees|exam fee", "Education Fees|tuition class fee",
            "Education Fees|semester fee", "Education Fees|repeat exam fee", "Education Fees|library fine",
            "Education Fees|registration fee", "Education Fees|online course",
            "Personal Care & Cosmetics|shampoo", "Personal Care & Cosmetics|soap", "Personal Care & Cosmetics|haircut",
            "Personal Care & Cosmetics|salon", "Personal Care & Cosmetics|toothpaste", "Personal Care & Cosmetics|face wash",
            "Personal Care & Cosmetics|cosmetics", "Personal Care & Cosmetics|perfume", "Personal Care & Cosmetics|lotion",
            "Mobile & Internet|reload", "Mobile & Internet|data package", "Mobile & Internet|dialog reload",
            "Mobile & Internet|mobitel reload", "Mobile & Internet|hutch", "Mobile & Internet|internet bill",
            "Mobile & Internet|fibre bill", "Mobile & Internet|phone bill", "Mobile & Internet|airtel",
            "Shopping|clothes", "Shopping|shoes", "Shopping|t shirt", "Shopping|bag", "Shopping|daraz order",
            "Shopping|online order", "Shopping|odel", "Shopping|groceries", "Shopping|keells", "Shopping|cargills food city",
            "Shopping|supermarket", "Shopping|arpico", "Shopping|headphones", "Shopping|phone cover",
            "Entertainment|movie", "Entertainment|cinema ticket", "Entertainment|netflix", "Entertainment|spotify",
            "Entertainment|concert", "Entertainment|game", "Entertainment|trip", "Entertainment|bowling",
            "Entertainment|youtube premium",
            "Health|medicine", "Health|pharmacy", "Health|doctor", "Health|channelling", "Health|panadol",
            "Health|hospital", "Health|dental", "Health|vitamins", "Health|lab test",
            "Gifts|gift", "Gifts|birthday gift", "Gifts|present", "Gifts|flowers", "Gifts|donation", "Gifts|almsgiving dana",
            "Others|misc", "Others|other", "Others|laundry", "Others|bank charges");

    private TrainingCorpus() {
    }
}
