package com.vehicle.parts;

import dev.langchain4j.model.chat.ChatLanguageModel;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.InjectMock;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class PartPairEvaluatorTest {

    @Inject
    PartPairEvaluator evaluator;

    @InjectMock
    ChatLanguageModel chatLanguageModel;
    
    @InjectMock
    EvaluationJobTracker jobTracker;

    @Test
    void testEvaluateMatch() throws InterruptedException {
        VehiclePart partA = new VehiclePart();
        partA.setPartId("100");
        partA.setDescription("Test");

        VehiclePart partB = new VehiclePart();
        partB.setPartId("100");
        partB.setDescription("Test");

        PartPair pair = new PartPair(partA, partB);
        EvaluationJob job = new EvaluationJob("test-1", Collections.singletonList(pair));
        
        Mockito.when(jobTracker.getJob("test-1")).thenReturn(job);
        Mockito.when(chatLanguageModel.generate(Mockito.anyString())).thenReturn("YES - They are identical");

        evaluator.evaluatePairsAsync("test-1");
        
        // Wait for async completion
        Thread.sleep(500);

        assertTrue(pair.getIsMatch());
        assertEquals("YES - They are identical", pair.getEvaluationReason());
        assertEquals(EvaluationJob.JobStatus.COMPLETED, job.getStatus());
    }

    @Test
    void testEvaluateNoMatch() throws InterruptedException {
        VehiclePart partA = new VehiclePart();
        partA.setPartId("100");
        partA.setDescription("Test A");

        VehiclePart partB = new VehiclePart();
        partB.setPartId("101");
        partB.setDescription("Test B");

        PartPair pair = new PartPair(partA, partB);
        EvaluationJob job = new EvaluationJob("test-2", Collections.singletonList(pair));

        Mockito.when(jobTracker.getJob("test-2")).thenReturn(job);
        Mockito.when(chatLanguageModel.generate(Mockito.anyString())).thenReturn("NO - Part IDs differ");

        evaluator.evaluatePairsAsync("test-2");
        
        // Wait for async completion
        Thread.sleep(500);

        assertFalse(pair.getIsMatch());
        assertEquals("NO - Part IDs differ", pair.getEvaluationReason());
        assertEquals(EvaluationJob.JobStatus.COMPLETED, job.getStatus());
    }
}
