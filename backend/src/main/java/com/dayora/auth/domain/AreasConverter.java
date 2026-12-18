package com.dayora.auth.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

/** Stores the chosen areas as a comma-separated list, e.g. "STUDY,MONEY". */
@Converter
public class AreasConverter implements AttributeConverter<Set<UserProfile.Area>, String> {

    @Override
    public String convertToDatabaseColumn(Set<UserProfile.Area> areas) {
        if (areas == null || areas.isEmpty()) return UserProfile.Area.ALL_CSV;
        return areas.stream().sorted().map(Enum::name).collect(Collectors.joining(","));
    }

    @Override
    public Set<UserProfile.Area> convertToEntityAttribute(String csv) {
        if (csv == null || csv.isBlank()) return EnumSet.allOf(UserProfile.Area.class);
        Set<UserProfile.Area> set = EnumSet.noneOf(UserProfile.Area.class);
        Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .forEach(s -> {
                    try {
                        set.add(UserProfile.Area.valueOf(s));
                    } catch (IllegalArgumentException ignored) {
                        // unknown value from an older/newer version: skip it
                    }
                });
        return set.isEmpty() ? EnumSet.allOf(UserProfile.Area.class) : set;
    }
}
