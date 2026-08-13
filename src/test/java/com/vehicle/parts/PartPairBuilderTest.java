package com.vehicle.parts;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class PartPairBuilderTest {

    @Inject
    PartPairBuilder pairBuilder;

    @Test
    void shouldSkipPairsWithSamePartIdAndDifferentParents() {
        String bomA = bomJson(
            item("P1", "Root P1", "X", item("A2", "Child A2", "Y")),
            item("A1", "Standalone A1", "X")
        );
        String bomB = bomJson(
            item("A1", "Root A1 in B", "X"), // Has different parent (root) so won't match Standalone A1 if somehow paths differed, but here both are root so parent=null
            item("P1", "Root P1", "P", item("B2", "Child B2", "Q"))
        );

        List<PartPair> pairs = pairBuilder.buildPairs(stream(bomA), stream(bomB));

        // A2 parent is P1, B2 parent is P1 -> Matches
        // P1 parent is null, A1 parent is null -> Matches P1 with A1. Also A1 matches with P1.
        assertEquals(3, pairs.size());
        assertTrue(containsPair(pairs, "P1", "A1"));
        assertTrue(containsPair(pairs, "A1", "P1"));
        assertTrue(containsPair(pairs, "A2", "B2"));
        assertFalse(containsPair(pairs, "A1", "A1"));
        assertFalse(containsPair(pairs, "A1", "B2"));
    }

    @Test
    void shouldNotRequireSameSfcByDefault() {
        String bomA = bomJson(
            item("P1", "Root P1", "X", item("A2", "Child A2", "Y"))
        );
        String bomB = bomJson(
            item("P1", "Root P1", "X", item("B2", "Child B2", "Z"))
        );

        List<PartPair> pairs = pairBuilder.buildPairs(stream(bomA), stream(bomB));

        // P1 == P1 skipped. A2 parent(P1) == B2 parent(P1) paired.
        assertEquals(1, pairs.size());
        assertTrue(containsPair(pairs, "A2", "B2"));
    }

    @Test
    void shouldFilterBySfcWhenConfigured() {
        String bomA = bomJson(
            item("P1", "Root P1", "X", item("A2", "Child A2", "Y"))
        );
        String bomB = bomJson(
            item("P1", "Root P1", "X", item("B2", "Child B2", "Z"))
        );

        List<PartPair> pairs = pairBuilder.buildPairs(stream(bomA), stream(bomB), true);

        // A2 sfc=Y, B2 sfc=Z. Filter enabled so it should be skipped.
        assertEquals(0, pairs.size());
        assertFalse(containsPair(pairs, "A2", "B2"));
    }

    private boolean containsPair(List<PartPair> pairs, String partIdA, String partIdB) {
        return pairs.stream().anyMatch(pair ->
            partIdA.equals(pair.getPartInBomA().getPartId()) &&
                partIdB.equals(pair.getPartInBomB().getPartId())
        );
    }

    private ByteArrayInputStream stream(String json) {
        return new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
    }

    private String bomJson(String... rootItems) {
        return "{\n" +
            "  \"data\": {\n" +
            "    \"equipments\": [\n" +
            "      {\n" +
            "        \"sceBomItems\": [" + String.join(",", rootItems) + "]\n" +
            "      }\n" +
            "    ]\n" +
            "  }\n" +
            "}";
    }

    private String item(String partId, String description, String sfc, String... children) {
        return "{\n" +
            "  \"partId\": \"" + partId + "\",\n" +
            "  \"description\": \"" + description + "\",\n" +
            "  \"sfc\": " + (sfc == null ? "null" : "\"" + sfc + "\"") + ",\n" +
            "  \"sceBomItems\": [" + String.join(",", children) + "]\n" +
            "}";
    }
}
