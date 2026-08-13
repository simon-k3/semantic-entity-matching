package com.vehicle.parts;

import dev.langchain4j.model.chat.ChatLanguageModel;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.List;
import java.util.stream.Collectors;

@ApplicationScoped
public class PartPairEvaluator {

    @Inject
    ChatLanguageModel chatLanguageModel;

    @ConfigProperty(name = "evaluation.prompt.type", defaultValue = "zero-shot")
    String promptType;

    @ConfigProperty(name = "evaluation.prompt.detail", defaultValue = "simple")
    String promptDetail;

    @Inject
    EvaluationJobTracker jobTracker;

    public void evaluatePairsAsync(String jobId) {
        EvaluationJob job = jobTracker.getJob(jobId);
        if (job == null) return;
        
        job.setStatus(EvaluationJob.JobStatus.RUNNING);

        Thread thread = new Thread(() -> {
            System.out.println("DEBUG: Starting async evaluation thread for Job: " + jobId);
            java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors.newFixedThreadPool(10);
            
            try {
                for (PartPair pair : job.getPairs()) {
                    executor.submit(() -> {
                        try {
                            evaluateSinglePair(pair);
                        } catch (Throwable t) {
                            System.out.println("DEBUG: Fatal error in single pair evaluation: " + t);
                        } finally {
                            job.incrementEvaluatedCount();
                        }
                    });
                }
                
                executor.shutdown();
                executor.awaitTermination(30, java.util.concurrent.TimeUnit.MINUTES);
                System.out.println("DEBUG: Job finished evaluation. Job ID: " + jobId);
                job.setStatus(EvaluationJob.JobStatus.COMPLETED);
            } catch (Throwable t) {
                System.out.println("DEBUG: Fatal error in executor loop: " + t);
                job.setStatus(EvaluationJob.JobStatus.FAILED);
                job.setErrorMessage(t.getMessage() != null ? t.getMessage() : t.toString());
            }
        });
        
        thread.setDaemon(true);
        thread.start();
    }

    private void evaluateSinglePair(PartPair pair) {
        if (pair == null || pair.getPartInBomA() == null || pair.getPartInBomB() == null) {
            return;
        }

        String prompt = buildPrompt(pair.getPartInBomA(), pair.getPartInBomB());
        
        try {
            System.out.println("DEBUG: LLM Evaluating Part A:" + pair.getPartInBomA().getPartId() + " Part B:" + pair.getPartInBomB().getPartId());
            String response = chatLanguageModel.generate(prompt);
            System.out.println("DEBUG: LLM Response received.");
            parseAndSetResult(pair, response.trim());
        } catch (Exception e) {
            System.out.println("DEBUG: LLM Exception - " + e.getMessage());
            e.printStackTrace();
            pair.setIsMatch(false);
            pair.setEvaluationReason("Error during LLM evaluation: " + e.getMessage());
        }
    }

    private String buildPrompt(VehiclePart partA, VehiclePart partB) {
        StringBuilder promptBuilder = new StringBuilder();

        if ("detailed".equalsIgnoreCase(promptDetail)) {
            promptBuilder.append("You are an expert Automotive Data Engineer managing a vehicle testing Bill of Materials (BOM). Your task is Entity Matching: you must determine if two component records describe the same functional part or are direct substitutes/cross-compatible, even if they are supplied by different manufacturers, use different terminology, or have completely different part IDs.\n\n");
            promptBuilder.append("CRITICAL RULES:\n");
            promptBuilder.append("1. DO NOT rely on Part IDs or Manufacturer names to determine a mismatch. Vehicle testing often uses parts from alternative suppliers (e.g., DEUTSCH vs. TYCO) or prototype IDs that function identically.\n");
            promptBuilder.append("2. Focus on the physical and functional attributes of the components (e.g., is it a 2-pin electrical housing? Is it an M8 hex bolt?).\n");
        } else {
            promptBuilder.append("Are these two parts identical? Answer YES or NO, followed by a short reason.\n");
        }

        if ("few-shot".equalsIgnoreCase(promptType)) {
            promptBuilder.append("\nExamples:\n");
            promptBuilder.append("Part A: [ID: 1001, Desc: Nut M8, SFC: 50] | Part B: [ID: 1001, Desc: Hex Nut M8, SFC: 50] -> YES - Description slight vary but identical ID and SFC.\n");
            promptBuilder.append("Part A: [ID: 1005, Desc: Bracket, SFC: null] | Part B: [ID: 1006, Desc: Bracket, SFC: null] -> NO - Different Part IDs.\n");
            promptBuilder.append("\nNow evaluate the following:\n");
        }

        promptBuilder.append("\nPart A: [ID: ").append(partA.getPartId())
            .append(", Desc: ").append(partA.getDescription())
            .append(", SFC: ").append(partA.getSfc())
            .append(", Path: ").append(partA.getPath() != null ? partA.getPath() : "Root").append("]\n");
            
        promptBuilder.append("Part B: [ID: ").append(partB.getPartId())
            .append(", Desc: ").append(partB.getDescription())
            .append(", SFC: ").append(partB.getSfc())
            .append(", Path: ").append(partB.getPath() != null ? partB.getPath() : "Root").append("]\n\n");

        promptBuilder.append("Please evaluate these two parts step-by-step using the following format:\n\n");
        promptBuilder.append("Step 1: Attribute Extraction\n");
        promptBuilder.append("    Extract the core functional type of Part A and Part B (e.g., Connector Housing, Fastener, Sensor).\n");
        promptBuilder.append("    Extract key technical specifications (e.g., dimensions, material, number of pins, voltage).\n\n");
        promptBuilder.append("Step 2: Hierarchy Context\n");
        promptBuilder.append("    Do these parts belong to the same vehicle system or sub-assembly?\n\n");
        promptBuilder.append("Step 3: Engineering Reasoning\n");
        promptBuilder.append("    Compare the functional attributes. Are these parts physically and functionally interchangeable in a vehicle assembly? Ignore differences in brand names, spelling, or part numbers. Explain your logic.\n\n");
        promptBuilder.append("Step 4: Conclusion\n");
        promptBuilder.append("    End your response STRICTLY with either 'MATCH: YES' or 'MATCH: NO'.");
        
        return promptBuilder.toString();
    }

    private void parseAndSetResult(PartPair pair, String response) {
        String upperResponse = response.toUpperCase();
        if (upperResponse.contains("MATCH: YES")) {
            pair.setIsMatch(true);
        } else if (upperResponse.contains("MATCH: NO")) {
            pair.setIsMatch(false);
        } else {
            // Fallback parsing if LLM disobeys the prompt slightly
            pair.setIsMatch(upperResponse.contains("YES"));
        }
        pair.setEvaluationReason(response);
    }
}
