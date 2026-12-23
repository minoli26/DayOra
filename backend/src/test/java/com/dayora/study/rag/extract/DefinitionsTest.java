package com.dayora.study.rag.extract;

import com.dayora.study.rag.RagFixtures;
import com.dayora.study.rag.extract.Definitions.Definition;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DefinitionsTest {

    @Test
    void findsDefinitionSentences() {
        List<Definition> defs = Definitions.find(String.join(" ", RagFixtures.NORMALISATION));
        assertThat(defs).extracting(Definition::term).contains("Normalisation", "Primary key", "Foreign key",
                "Transitive dependency", "Denormalisation");
        assertThat(defs.stream().filter(d -> d.term().equals("Primary key")).findFirst().orElseThrow().definition())
                .contains("column or set of columns");
    }

    @Test
    void colonAndDashStyleBullets() {
        assertThat(Definitions.parse("Cohesion: how strongly the parts of a module belong together")).isNotNull()
                .extracting(Definition::term).isEqualTo("Cohesion");
        assertThat(Definitions.parse("Heap \u2013 a complete binary tree with the heap property")).isNotNull();
    }

    @Test
    void headingRunIntoTheFirstSentenceIsSplitOff() {
        assertThat(Definitions.find("Hash Tables A hash table is a data structure that maps keys to values."))
                .extracting(Definition::term).containsExactly("Hash table");
        assertThat(Definitions.parse("high the table is resized and every key is rehashed")).isNull();
        assertThat(Definitions.parse("Microservices and Event-Driven Architecture Microservices are small services that "
                + "each own their data")).extracting(Definition::term).isEqualTo("Microservices");
        assertThat(Definitions.parse("Eventual consistency means that copies of data become consistent later"))
                .extracting(Definition::definition).isEqualTo("Copies of data become consistent later");
    }

    @Test
    void ignoresSentencesThatAreNotDefinitions() {
        assertThat(Definitions.parse("This is very important for the exam next week")).isNull();
        assertThat(Definitions.parse("It is in the second table")).isNull();
        assertThat(Definitions.parse("The table is in 2NF now that the key is fixed")).isNull();
        assertThat(Definitions.parse("Summary: choose the style that best serves the quality attributes")).isNull();
        assertThat(Definitions.parse("A collision happens when two different keys are mapped to one bucket")).isNull();
    }
}
