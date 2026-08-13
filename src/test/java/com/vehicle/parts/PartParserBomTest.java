package com.vehicle.parts;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class PartParserBomTest {

    @Inject
    PartParser partParser;

    @Test
    void testParseBomWithPath() {
        InputStream bomStream = getClass().getClassLoader().getResourceAsStream("boms/bom-test.json");
        assertNotNull(bomStream, "bom-test.json should exist");

        List<VehiclePart> parts = partParser.parseBomJson(bomStream);
        assertNotNull(parts);
        assertFalse(parts.isEmpty(), "Should parse at least one part");

        // Find the part TEST-LEAF-INSTR with the expected path
        Optional<VehiclePart> leafPartOpt = parts.stream()
            .filter(p -> "TEST-LEAF-INSTR".equals(p.getPartId()) && 
                         p.getPath() != null &&
                         p.getPath().contains("TEST-ROOT-001") && 
                         p.getPath().contains("TEST-CHILD-001"))
            .findFirst();

        assertTrue(leafPartOpt.isPresent(), "Part TEST-LEAF-INSTR with path containing TEST-ROOT-001 and TEST-CHILD-001 should be found");

        VehiclePart part = leafPartOpt.get();
        assertEquals("TEST-LEAF-INSTR", part.getPartId());
        assertEquals("Instructions, Synthetic Installation Guide", part.getDescription());
        assertEquals("OSZ270", part.getSfc());
        
        String expectedPath = "(partId: TEST-ROOT-001, description: Software, Synthetic Root Module Activation, sfc: AAA710)/" +
                             "(partId: TEST-CHILD-001, description: Software, Synthetic Child Key Component 1, sfc: OSX310)";
        assertEquals(expectedPath, part.getPath(), "Path should match expected format");
    }

    @Test
    void testParseBomWithMultipleOccurrences() {
        InputStream bomStream = getClass().getClassLoader().getResourceAsStream("boms/bom-test.json");
        assertNotNull(bomStream, "bom-test.json should exist");

        List<VehiclePart> parts = partParser.parseBomJson(bomStream);

        // TEST-LEAF-INSTR appears multiple times with different paths
        long leafCount = parts.stream()
            .filter(p -> "TEST-LEAF-INSTR".equals(p.getPartId()))
            .count();

        assertTrue(leafCount >= 2, "Part TEST-LEAF-INSTR should appear at least twice with different paths");
    }

    @Test
    void testParseBomRootParts() {
        InputStream bomStream = getClass().getClassLoader().getResourceAsStream("boms/bom-test.json");
        assertNotNull(bomStream, "bom-test.json should exist");

        List<VehiclePart> parts = partParser.parseBomJson(bomStream);

        // Root part TEST-ROOT-001 should have empty or null path
        Optional<VehiclePart> rootPart = parts.stream()
            .filter(p -> "TEST-ROOT-001".equals(p.getPartId()))
            .findFirst();

        assertTrue(rootPart.isPresent(), "Root part TEST-ROOT-001 should be found");
        assertTrue(rootPart.get().getPath() == null || rootPart.get().getPath().isEmpty(), 
                  "Root part should have no path");
    }
}
