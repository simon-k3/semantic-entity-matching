package com.vehicle.parts;

import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.multipart.FileUpload;

import java.io.FileInputStream;
import java.io.InputStream;
import java.io.File;
import java.io.FileReader;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import dev.langchain4j.model.embedding.EmbeddingModel;
import org.eclipse.microprofile.config.inject.ConfigProperty;

@Path("/api/dashboard")
@Produces(MediaType.APPLICATION_JSON)
public class EvaluationDashboardResource {

    @Inject
    PartParser partParser;

    @Inject
    PartPairBuilder pairBuilder;

    @Inject
    EvaluationJobTracker jobTracker;

    @Inject
    PartPairEvaluator pairEvaluator;

    @Inject
    EmbeddingService embeddingService;

    @Inject
    ObjectMapper objectMapper;
    
    @ConfigProperty(name = "evaluation.embedding.match.threshold", defaultValue = "0.85")
    double embeddingThreshold;

    @POST
    @Path("/stage")
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    public Response stageFiles(
            @RestForm("bomA") FileUpload bomA,
            @RestForm("bomB") FileUpload bomB,
            @RestForm("goldenCsv") FileUpload goldenCsv) throws Exception {

        File cacheFile = new File("src/main/resources/boms/pairs_cache.json");
        List<PartPair> pairs = new ArrayList<>();

        if (goldenCsv != null) {
            // Parse the CSV
            try (Reader reader = new FileReader(goldenCsv.filePath().toFile());
                 CSVParser csvParser = new CSVParser(reader, CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).build())) {
                for (CSVRecord csvRecord : csvParser) {
                    String partAJson = csvRecord.get("Part_A");
                    String partBJson = csvRecord.get("Part_B");
                    
                    VehiclePart partA = objectMapper.readValue(partAJson, VehiclePart.class);
                    VehiclePart partB = objectMapper.readValue(partBJson, VehiclePart.class);
                    
                    PartPair pair = new PartPair(partA, partB);
                    pair.setGroundTruth(csvRecord.get("Ground_Truth"));
                    pair.setGoldenDifficultyBucket(csvRecord.get("Difficulty_Bucket"));
                    pair.setSimulatedIssue(csvRecord.get("EM_Issue_Simulated"));
                    pairs.add(pair);
                }
            }
        } else if (bomA == null && bomB == null && cacheFile.exists()) {
            // CACHE HIT: Load pre-calculated pairs with scores
            pairs = objectMapper.readValue(cacheFile, new TypeReference<List<PartPair>>() {
            });
        } else {
            // CACHE MISS: Compute from scratch
            String pathA = bomA != null ? bomA.filePath().toString() : "src/main/resources/boms/bom-a.json";
            String pathB = bomB != null ? bomB.filePath().toString() : "src/main/resources/boms/bom-b.json";

            java.io.File fileA = new java.io.File(pathA);
            java.io.File fileB = new java.io.File(pathB);

            if (!fileA.exists() || !fileB.exists()) {
                return Response.status(Response.Status.BAD_REQUEST)
                        .entity("{\"error\": \"Default BOM files not found\"}").build();
            }

            List<VehiclePart> partsA;
            List<VehiclePart> partsB;
            try (InputStream streamA = new FileInputStream(fileA);
                    InputStream streamB = new FileInputStream(fileB)) {
                partsA = partParser.parseBomJson(streamA);
                partsB = partParser.parseBomJson(streamB);
            }

            pairs = pairBuilder.buildPairs(partsA, partsB);
        }

        boolean isCacheHit = (goldenCsv == null && bomA == null && bomB == null && cacheFile.exists());

        if (!isCacheHit) {
            // 1. Extract all unique parts
            Set<VehiclePart> uniqueParts = new HashSet<>();
            for (PartPair pair : pairs) {
                if (pair.getPartInBomA() != null)
                    uniqueParts.add(pair.getPartInBomA());
                if (pair.getPartInBomB() != null)
                    uniqueParts.add(pair.getPartInBomB());
            }

            // 2. Generate embeddings in parallel
            EmbeddingModel model = embeddingService.getEmbeddingModel();
            Map<VehiclePart, float[]> partEmbeddings = new ConcurrentHashMap<>();
            uniqueParts.parallelStream().forEach(part -> {
                try {
                    float[] vector = model.embed(part.toEmbeddingText()).content().vector();
                    partEmbeddings.put(part, vector);
                } catch (Exception e) {
                    // Fallback to zeros if embedding fails for an edge case
                    partEmbeddings.put(part, new float[384]);
                }
            });

            // 3. Assign similarity scores
            for (PartPair pair : pairs) {
                float[] embA = partEmbeddings.get(pair.getPartInBomA());
                float[] embB = partEmbeddings.get(pair.getPartInBomB());

                double sim = 0.0;
                if (embA != null && embB != null) {
                    sim = cosineSimilarity(embA, embB);
                }
                pair.setSimilarityScore(sim);
            }

            if (goldenCsv == null) {
                // Overwrite cache
                objectMapper.writeValue(cacheFile, pairs);
            }
        }

        // 4. Bucket pairs by score
        List<PartPair> bucket1 = new ArrayList<>(); // 0.95 - 1.0
        List<PartPair> bucket2 = new ArrayList<>(); // 0.80 - 0.95
        List<PartPair> bucket3 = new ArrayList<>(); // 0.50 - 0.80
        List<PartPair> bucket4 = new ArrayList<>(); // 0.00 - 0.50

        for (PartPair pair : pairs) {
            double sim = pair.getSimilarityScore() != null ? pair.getSimilarityScore() : 0.0;
            if (sim >= 0.95) {
                bucket1.add(pair);
            } else if (sim >= 0.80) {
                bucket2.add(pair);
            } else if (sim >= 0.50) {
                bucket3.add(pair);
            } else {
                bucket4.add(pair);
            }
        }

        // 5. Sample randomly (unless Golden Dataset)
        List<PartPair> sampledPairs = new ArrayList<>();
        if (goldenCsv != null) {
            sampledPairs.addAll(pairs);
        } else {
            sampleInto(sampledPairs, bucket1, 100);
            sampleInto(sampledPairs, bucket2, 150);
            sampleInto(sampledPairs, bucket3, 150);
            sampleInto(sampledPairs, bucket4, 100);
        }

        String jobId = jobTracker.createJob(sampledPairs);

        Map<String, Object> result = new HashMap<>();
        result.put("jobId", jobId);
        result.put("pairCount", pairs.size());
        result.put("sampledCount", sampledPairs.size());

        return Response.ok(result).build();
    }

    private double cosineSimilarity(float[] vectorA, float[] vectorB) {
        double dotProduct = 0.0;
        double normA = 0.0;
        double normB = 0.0;
        int length = Math.min(vectorA.length, vectorB.length);
        for (int i = 0; i < length; i++) {
            dotProduct += vectorA[i] * vectorB[i];
            normA += vectorA[i] * vectorA[i];
            normB += vectorB[i] * vectorB[i];
        }
        if (normA == 0 || normB == 0)
            return 0.0;
        return dotProduct / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    private void sampleInto(List<PartPair> dest, List<PartPair> source, int count) {
        java.util.Collections.shuffle(source);
        int take = Math.min(count, source.size());
        dest.addAll(source.subList(0, take));
    }

    @POST
    @Path("/trigger/{jobId}")
    public Response triggerEvaluation(@PathParam("jobId") String jobId) {
        EvaluationJob job = jobTracker.getJob(jobId);
        if (job == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }

        pairEvaluator.evaluatePairsAsync(jobId);
        return Response.accepted().build();
    }

    @GET
    @Path("/status/{jobId}")
    public Response getStatus(@PathParam("jobId") String jobId) {
        EvaluationJob job = jobTracker.getJob(jobId);
        if (job == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }

        Map<String, Object> status = new HashMap<>();
        status.put("jobId", job.getJobId());
        status.put("status", job.getStatus().name());
        status.put("totalCount", job.getTotalCount());
        status.put("evaluatedCount", job.getEvaluatedCount());
        if (job.getErrorMessage() != null) {
            status.put("errorMessage", job.getErrorMessage());
        }

        return Response.ok(status).build();
    }

    @GET
    @Path("/staged/{jobId}")
    @Produces(MediaType.TEXT_HTML)
    public Response getStagedHtml(@PathParam("jobId") String jobId) {
        EvaluationJob job = jobTracker.getJob(jobId);
        if (job == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }

        StringBuilder html = new StringBuilder();
        html.append(
                "<table><tr><th>Part A ID</th><th>Part A Desc</th><th>Part B ID</th><th>Part B Desc</th><th>Cos. Sim.</th><th>Ground Truth</th><th>Issue</th></tr>");

        for (PartPair pair : job.getPairs()) {
            String scoreStr = pair.getSimilarityScore() != null ? String.format("%.3f", pair.getSimilarityScore())
                    : "N/A";
            String gt = pair.getGroundTruth();
            String issue = pair.getSimulatedIssue();
            
            html.append("<tr>")
                    .append("<td>").append(pair.getPartInBomA().getPartId()).append("</td>")
                    .append("<td>").append(pair.getPartInBomA().getDescription()).append("</td>")
                    .append("<td>").append(pair.getPartInBomB().getPartId()).append("</td>")
                    .append("<td>").append(pair.getPartInBomB().getDescription()).append("</td>")
                    .append("<td><strong>").append(scoreStr).append("</strong></td>")
                    .append("<td>").append(gt != null ? gt : "N/A").append("</td>")
                    .append("<td>").append(issue != null ? issue : "N/A").append("</td>")
                    .append("</tr>");

            html.append("<tr style='font-size: 0.8em; color: #777; background-color: #fafafa;'>")
                    .append("<td colspan='2'><code>")
                    .append(pair.getPartInBomA().getPath() != null ? pair.getPartInBomA().getPath() : "Root")
                    .append("</code></td>")
                    .append("<td colspan='2'><code>")
                    .append(pair.getPartInBomB().getPath() != null ? pair.getPartInBomB().getPath() : "Root")
                    .append("</code></td>")
                    .append("<td colspan='3'></td>")
                    .append("</tr>");
        }

        html.append("</table>");

        return Response.ok(html.toString()).build();
    }

    @GET
    @Path("/results/{jobId}")
    @Produces(MediaType.TEXT_HTML)
    public Response getResultsHtml(@PathParam("jobId") String jobId) {
        EvaluationJob job = jobTracker.getJob(jobId);
        if (job == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }

        List<PartPair> bucket1 = new ArrayList<>(); // 0.95 - 1.0
        List<PartPair> bucket2 = new ArrayList<>(); // 0.80 - 0.95
        List<PartPair> bucket3 = new ArrayList<>(); // 0.50 - 0.80
        List<PartPair> bucket4 = new ArrayList<>(); // 0.00 - 0.50

        for (PartPair pair : job.getPairs()) {
            String goldenBucket = pair.getGoldenDifficultyBucket();
            
            if (goldenBucket != null && !goldenBucket.trim().isEmpty()) {
                if (goldenBucket.equalsIgnoreCase("Bucket 1") || goldenBucket.contains("1")) {
                    bucket1.add(pair);
                } else if (goldenBucket.equalsIgnoreCase("Bucket 2") || goldenBucket.contains("2")) {
                    bucket2.add(pair);
                } else if (goldenBucket.equalsIgnoreCase("Bucket 3") || goldenBucket.contains("3")) {
                    bucket3.add(pair);
                } else {
                    bucket4.add(pair);
                }
            } else {
                double sim = pair.getSimilarityScore() != null ? pair.getSimilarityScore() : 0.0;
                if (sim >= 0.95) {
                    bucket1.add(pair);
                } else if (sim >= 0.80) {
                    bucket2.add(pair);
                } else if (sim >= 0.50) {
                    bucket3.add(pair);
                } else {
                    bucket4.add(pair);
                }
            }
        }

        StringBuilder html = new StringBuilder();
        appendBucketSection(html, "Bucket 1 (0.95 - 1.00)", bucket1, true);
        appendBucketSection(html, "Bucket 2 (0.80 - 0.95)", bucket2, false);
        appendBucketSection(html, "Bucket 3 (0.50 - 0.80)", bucket3, false);
        appendBucketSection(html, "Bucket 4 (0.00 - 0.50)", bucket4, false);

        return Response.ok(html.toString()).build();
    }

    private void appendBucketSection(StringBuilder html, String label, List<PartPair> pairs, boolean openByDefault) {
        html.append("<details").append(openByDefault ? " open" : "").append(" style='margin-bottom: 12px;'>");
        html.append("<summary style='cursor: pointer; font-weight: 600;'>")
                .append(label)
                .append(" - ")
                .append(pairs.size())
                .append(" results</summary>");

        if (pairs.isEmpty()) {
            html.append("<p style='margin: 10px 0;'>No results in this bucket.</p>");
            html.append("</details>");
            return;
        }

        // Metrics computation
        int tpLLM = 0, fpLLM = 0, fnLLM = 0, tnLLM = 0;
        int tpEmb = 0, fpEmb = 0, fnEmb = 0, tnEmb = 0;
        int nLLM = 0, nEmb = 0;
        boolean hasGoldenData = false;

        for (PartPair pair : pairs) {
            boolean modelMatch = Boolean.TRUE.equals(pair.getIsMatch());
            boolean embMatch = pair.getSimilarityScore() != null && pair.getSimilarityScore() > embeddingThreshold;
            String gt = pair.getGroundTruth();
            
            if (gt != null && !gt.isEmpty()) {
                hasGoldenData = true;
                boolean gtMatch = "MATCH".equalsIgnoreCase(gt);
                
                if (pair.getIsMatch() != null) {
                    nLLM++;
                    if (modelMatch && gtMatch) tpLLM++;
                    else if (modelMatch && !gtMatch) fpLLM++;
                    else if (!modelMatch && gtMatch) fnLLM++;
                    else if (!modelMatch && !gtMatch) tnLLM++;
                }
                
                if (pair.getSimilarityScore() != null) {
                    nEmb++;
                    if (embMatch && gtMatch) tpEmb++;
                    else if (embMatch && !gtMatch) fpEmb++;
                    else if (!embMatch && gtMatch) fnEmb++;
                    else if (!embMatch && !gtMatch) tnEmb++;
                }
            }
        }

        if (hasGoldenData) {
            double precLLM = (tpLLM + fpLLM) > 0 ? (double) tpLLM / (tpLLM + fpLLM) : 0.0;
            double recLLM = (tpLLM + fnLLM) > 0 ? (double) tpLLM / (tpLLM + fnLLM) : 0.0;
            double specLLM = (tnLLM + fpLLM) > 0 ? (double) tnLLM / (tnLLM + fpLLM) : 0.0;
            double accLLM = nLLM > 0 ? (double) (tpLLM + tnLLM) / nLLM : 0.0;
            double f1LLM = (precLLM + recLLM) > 0 ? 2 * (precLLM * recLLM) / (precLLM + recLLM) : 0.0;

            double precEmb = (tpEmb + fpEmb) > 0 ? (double) tpEmb / (tpEmb + fpEmb) : 0.0;
            double recEmb = (tpEmb + fnEmb) > 0 ? (double) tpEmb / (tpEmb + fnEmb) : 0.0;
            double specEmb = (tnEmb + fpEmb) > 0 ? (double) tnEmb / (tnEmb + fpEmb) : 0.0;
            double accEmb = nEmb > 0 ? (double) (tpEmb + tnEmb) / nEmb : 0.0;
            double f1Emb = (precEmb + recEmb) > 0 ? 2 * (precEmb * recEmb) / (precEmb + recEmb) : 0.0;

            html.append("<div style='background: #f9f9f9; padding: 10px; margin: 10px 0; border: 1px solid #ddd; border-radius: 4px; display: flex; gap: 20px;'>")
                .append("<div style='flex: 1;'>")
                .append("<strong>LLM Evaluation Metrics:</strong><br>")
                .append(String.format("TP: %d | FP: %d | FN: %d | TN: %d <br>", tpLLM, fpLLM, fnLLM, tnLLM))
                .append(String.format("<strong>Accuracy:</strong> %.2f | ", accLLM))
                .append(String.format("<strong>Specificity:</strong> %.2f <br>", specLLM))
                .append(String.format("<strong>Precision:</strong> %.2f | ", precLLM))
                .append(String.format("<strong>Recall:</strong> %.2f | ", recLLM))
                .append(String.format("<strong>F1-Score:</strong> %.2f", f1LLM))
                .append("</div>")
                .append("<div style='flex: 1;'>")
                .append("<strong>Embedding Metrics (Threshold > ").append(embeddingThreshold).append("):</strong><br>")
                .append(String.format("TP: %d | FP: %d | FN: %d | TN: %d <br>", tpEmb, fpEmb, fnEmb, tnEmb))
                .append(String.format("<strong>Accuracy:</strong> %.2f | ", accEmb))
                .append(String.format("<strong>Specificity:</strong> %.2f <br>", specEmb))
                .append(String.format("<strong>Precision:</strong> %.2f | ", precEmb))
                .append(String.format("<strong>Recall:</strong> %.2f | ", recEmb))
                .append(String.format("<strong>F1-Score:</strong> %.2f", f1Emb))
                .append("</div>")
                .append("</div>");
        }

        html.append(
                "<table><tr><th>Part A ID</th><th>Part A Desc</th><th>Part B ID</th><th>Part B Desc</th><th>Cos. Sim.</th><th>Match</th><th>Ground Truth</th><th>Issue</th><th>Reason</th></tr>");

        for (PartPair pair : pairs) {
            boolean isMatch = Boolean.TRUE.equals(pair.getIsMatch());
            String gt = pair.getGroundTruth();
            boolean isGtMatch = "MATCH".equalsIgnoreCase(gt);
            
            // Highlight errors if evaluated and golden data exists
            String color = "#ffffff";
            if (pair.getIsMatch() != null) {
                if (gt != null && !gt.isEmpty()) {
                    if (isMatch == isGtMatch) color = "#d4edda"; // Correct (TP/TN)
                    else color = "#f8d7da"; // Incorrect (FP/FN)
                } else {
                    color = isMatch ? "#d4edda" : "#f8d7da";
                }
            }
            
            String scoreStr = pair.getSimilarityScore() != null ? String.format("%.3f", pair.getSimilarityScore())
                    : "N/A";

            html.append("<tr style='background-color: ").append(color).append(";'>")
                    .append("<td>").append(pair.getPartInBomA().getPartId()).append("</td>")
                    .append("<td>").append(pair.getPartInBomA().getDescription()).append("</td>")
                    .append("<td>").append(pair.getPartInBomB().getPartId()).append("</td>")
                    .append("<td>").append(pair.getPartInBomB().getDescription()).append("</td>")
                    .append("<td><strong>").append(scoreStr).append("</strong></td>")
                    .append("<td>").append(pair.getIsMatch() != null ? (isMatch ? "YES" : "NO") : "N/A").append("</td>")
                    .append("<td>").append(gt != null ? gt : "N/A").append("</td>")
                    .append("<td>").append(pair.getSimulatedIssue() != null ? pair.getSimulatedIssue() : "N/A").append("</td>")
                    .append("<td>").append(pair.getEvaluationReason() != null ? pair.getEvaluationReason() : "N/A")
                    .append("</td>")
                    .append("</tr>");

            html.append("<tr style='font-size: 0.8em; color: #777; background-color: ").append(color).append("90;'>")
                    .append("<td colspan='2'><code>")
                    .append(pair.getPartInBomA().getPath() != null ? pair.getPartInBomA().getPath() : "Root")
                    .append("</code></td>")
                    .append("<td colspan='2'><code>")
                    .append(pair.getPartInBomB().getPath() != null ? pair.getPartInBomB().getPath() : "Root")
                    .append("</code></td>")
                    .append("<td colspan='5'></td>")
                    .append("</tr>");
        }

        html.append("</table>");
        html.append("</details>");
    }

    @GET
    @Path("/export/raw/{jobId}")
    @Produces("text/csv")
    public Response exportRaw(@PathParam("jobId") String jobId) {
        EvaluationJob job = jobTracker.getJob(jobId);
        if (job == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }

        StringBuilder csv = new StringBuilder();
        csv.append("Pair_ID,Difficulty_Bucket,Ground_Truth,Model,Predicted_Label,Raw_Score,Outcome,EM_Issue_Simulated,LLM_Reasoning\n");

        for (PartPair pair : job.getPairs()) {
            String bucket = pair.getGoldenDifficultyBucket() != null ? pair.getGoldenDifficultyBucket() : "N/A";
            String gt = pair.getGroundTruth() != null ? pair.getGroundTruth() : "N/A";
            String issue = pair.getSimulatedIssue() != null ? pair.getSimulatedIssue().replace("\"", "\"\"") : "N/A";
            String pairId = pair.getPartInBomA().getPartId() + "-" + pair.getPartInBomB().getPartId();

            // LLM Row
            boolean llmMatch = Boolean.TRUE.equals(pair.getIsMatch());
            String llmPredicted = pair.getIsMatch() != null ? (llmMatch ? "YES" : "NO") : "N/A";
            String llmScore = "N/A";
            String llmOutcome = getOutcome(llmPredicted, gt);
            String llmReasoning = pair.getEvaluationReason() != null ? pair.getEvaluationReason().replace("\"", "\"\"") : "N/A";
            csv.append(String.format("\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\"\n",
                    pairId, bucket, gt, "LLM", llmPredicted, llmScore, llmOutcome, issue, llmReasoning));

            // Embedding Row
            boolean embMatch = pair.getSimilarityScore() != null && pair.getSimilarityScore() > embeddingThreshold;
            String embPredicted = pair.getSimilarityScore() != null ? (embMatch ? "YES" : "NO") : "N/A";
            String embScore = pair.getSimilarityScore() != null ? String.format(java.util.Locale.US, "%.4f", pair.getSimilarityScore()) : "N/A";
            String embOutcome = getOutcome(embPredicted, gt);
            String embReasoning = "N/A";
            csv.append(String.format("\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\"\n",
                    pairId, bucket, gt, "Embedding", embPredicted, embScore, embOutcome, issue, embReasoning));
        }

        return Response.ok(csv.toString())
                .header("Content-Disposition", "attachment; filename=\"raw_predictions.csv\"")
                .build();
    }

    private String getOutcome(String predicted, String gt) {
        if ("N/A".equals(predicted) || "N/A".equals(gt)) return "N/A";
        boolean p = "YES".equalsIgnoreCase(predicted);
        boolean g = "MATCH".equalsIgnoreCase(gt);
        if (p && g) return "TP";
        if (p && !g) return "FP";
        if (!p && g) return "FN";
        return "TN";
    }

    @GET
    @Path("/export/summary/{jobId}")
    @Produces("text/csv")
    public Response exportSummary(@PathParam("jobId") String jobId) {
        EvaluationJob job = jobTracker.getJob(jobId);
        if (job == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }

        StringBuilder csv = new StringBuilder();
        csv.append("Model,Bucket,N,TP,FP,FN,TN,Precision,Recall,Specificity,Accuracy,F1\n");

        Map<String, List<PartPair>> buckets = new HashMap<>();
        for (PartPair pair : job.getPairs()) {
            String b = pair.getGoldenDifficultyBucket();
            if (b == null || b.trim().isEmpty()) b = "Unbucketed";
            buckets.computeIfAbsent(b, k -> new ArrayList<>()).add(pair);
        }

        List<String> bucketNames = new ArrayList<>(buckets.keySet());
        java.util.Collections.sort(bucketNames);

        appendSummaryRows(csv, "LLM", bucketNames, buckets, job.getPairs(), true);
        appendSummaryRows(csv, "Embedding", bucketNames, buckets, job.getPairs(), false);

        return Response.ok(csv.toString())
                .header("Content-Disposition", "attachment; filename=\"summary_metrics.csv\"")
                .build();
    }

    private void appendSummaryRows(StringBuilder csv, String modelName, List<String> bucketNames, Map<String, List<PartPair>> buckets, List<PartPair> allPairs, boolean isLLM) {
        for (String b : bucketNames) {
            appendSummaryRow(csv, modelName, b, buckets.get(b), isLLM);
        }
        appendSummaryRow(csv, modelName, "Pooled", allPairs, isLLM);
    }

    private void appendSummaryRow(StringBuilder csv, String modelName, String bucketName, List<PartPair> pairs, boolean isLLM) {
        int tp = 0, fp = 0, fn = 0, tn = 0;
        int n = 0;
        for (PartPair p : pairs) {
            if (p.getGroundTruth() == null || p.getGroundTruth().isEmpty()) continue;
            
            boolean gtMatch = "MATCH".equalsIgnoreCase(p.getGroundTruth());
            boolean modelMatch = false;
            boolean hasPred = false;
            
            if (isLLM) {
                if (p.getIsMatch() != null) {
                    modelMatch = p.getIsMatch();
                    hasPred = true;
                }
            } else {
                if (p.getSimilarityScore() != null) {
                    modelMatch = p.getSimilarityScore() > embeddingThreshold;
                    hasPred = true;
                }
            }
            
            if (hasPred) {
                n++;
                if (modelMatch && gtMatch) tp++;
                else if (modelMatch && !gtMatch) fp++;
                else if (!modelMatch && gtMatch) fn++;
                else if (!modelMatch && !gtMatch) tn++;
            }
        }

        if (n == 0) return;

        double prec = (tp + fp) > 0 ? (double) tp / (tp + fp) : 0.0;
        double rec = (tp + fn) > 0 ? (double) tp / (tp + fn) : 0.0;
        double spec = (tn + fp) > 0 ? (double) tn / (tn + fp) : 0.0;
        double acc = (double) (tp + tn) / n;
        double f1 = (prec + rec) > 0 ? 2 * (prec * rec) / (prec + rec) : 0.0;

        String precStr = String.format(java.util.Locale.US, "%.4f", prec);
        String recStr = String.format(java.util.Locale.US, "%.4f", rec);
        String specStr = String.format(java.util.Locale.US, "%.4f", spec);
        String accStr = String.format(java.util.Locale.US, "%.4f", acc);
        String f1Str = String.format(java.util.Locale.US, "%.4f", f1);

        if (!bucketName.equals("Pooled")) {
            boolean isMatchBucket = bucketName.contains("1") || bucketName.contains("3");
            boolean isNonMatchBucket = bucketName.contains("2") || bucketName.contains("4");
            
            if (isMatchBucket) {
                precStr = "";
                specStr = "";
                f1Str = "";
            } else if (isNonMatchBucket) {
                precStr = "";
                recStr = "";
                f1Str = "";
            }
        }

        csv.append(String.format("\"%s\",\"%s\",%d,%d,%d,%d,%d,%s,%s,%s,%s,%s\n",
                modelName, bucketName, n, tp, fp, fn, tn, precStr, recStr, specStr, accStr, f1Str));
    }
}
