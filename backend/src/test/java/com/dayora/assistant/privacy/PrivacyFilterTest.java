package com.dayora.assistant.privacy;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PrivacyFilterTest {

    @Test
    void personalDetailsAreReplacedButAmountsAndDatesStay() {
        var r = PrivacyFilter.clean("I am Nimal Perera, mail nimal.p@uni.lk or call +94 77 123 4567. "
                + "Card 4111 1111 1111 1111, NIC 200012345678. Spent Rs. 4,500 on 2026-12-20.", List.of("Nimal Perera", "Nimal", "Perera"));
        assertThat(r.text()).doesNotContain("Nimal", "Perera", "nimal.p@uni.lk", "123 4567", "4111", "200012345678")
                .contains("[name]", "[email]", "[phone]", "[number]", "[id]", "Rs. 4,500", "2026-12-20");
        assertThat(r.removed()).isEqualTo(5);  // e-mail, card, NIC, phone and the full name once
    }

    @Test
    void shortNamesAndOrdinaryWordsAreLeftAlone() {
        assertThat(PrivacyFilter.clean("Lunch at Al Amir cost Rs. 950", List.of("Al")).text())
                .isEqualTo("Lunch at Al Amir cost Rs. 950");
        assertThat(PrivacyFilter.clean("Free from 14:00 to 16:30 on 3 days", List.of()).text())
                .isEqualTo("Free from 14:00 to 16:30 on 3 days");
    }
}
