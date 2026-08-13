package com.vehicle.parts;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class EvaluationDashboardResourceTest {

    @Inject
    EvaluationDashboardResource dashboardResource;

    @Inject
    EvaluationJobTracker jobTracker;

    @Test
    void testExportRawIncludesLLMReasoning() {
        VehiclePart partA = new VehiclePart();
        partA.setPartId("PART-A");
        partA.setDescription("Engine Bolt M8");

        VehiclePart partB = new VehiclePart();
        partB.setPartId("PART-B");
        partB.setDescription("Hex Bolt M8");

        PartPair pair = new PartPair(partA, partB);
        pair.setIsMatch(true);
        pair.setEvaluationReason("MATCH: YES - Specifications match");
        pair.setSimilarityScore(0.92);
        pair.setGroundTruth("MATCH");
        pair.setGoldenDifficultyBucket("Bucket 1");
        pair.setSimulatedIssue("Description variation");

        String jobId = jobTracker.createJob(Collections.singletonList(pair));

        Response response = dashboardResource.exportRaw(jobId);
        assertEquals(200, response.getStatus());

        String csv = (String) response.getEntity();
        String[] lines = csv.split("\n");

        assertTrue(lines.length >= 3);
        assertEquals("Pair_ID,Difficulty_Bucket,Ground_Truth,Model,Predicted_Label,Raw_Score,Outcome,EM_Issue_Simulated,LLM_Reasoning", lines[0]);

        // LLM Row
        assertTrue(lines[1].contains("\"LLM\""));
        assertTrue(lines[1].contains("\"MATCH: YES - Specifications match\""));

        // Embedding Row
        assertTrue(lines[2].contains("\"Embedding\""));
        assertTrue(lines[2].endsWith(",\"N/A\""));
    }
}
