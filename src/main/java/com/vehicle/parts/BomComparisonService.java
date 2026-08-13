package com.vehicle.parts;

import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingSearchResult;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.*;

@ApplicationScoped
public class BomComparisonService {

    @Inject
    PgVectorDocumentStore vectorStore;

    @Inject
    EmbeddingService embeddingService;

    private static final String BOM_A_TAG = "BOM_A";
    private static final String BOM_B_TAG = "BOM_B";
    private static final double SIMILARITY_THRESHOLD = 0.5;

    public BomComparison compareBoms(List<VehiclePart> bomA, List<VehiclePart> bomB) {
        storeBomWithTag(bomA, BOM_A_TAG);
        
        List<BomComparison.BomMatch> exactMatches = new ArrayList<>();
        List<BomComparison.BomMatch> similarParts = new ArrayList<>();
        List<VehiclePart> uniqueInBomB = new ArrayList<>();
        Set<String> matchedBomAPartIds = new HashSet<>();

        for (VehiclePart partB : bomB) {
            VehiclePart exactMatch = findExactMatch(bomA, partB.getPartId());
            
            if (exactMatch != null) {
                exactMatches.add(new BomComparison.BomMatch(
                    exactMatch, partB, 1.0, "EXACT"
                ));
                matchedBomAPartIds.add(exactMatch.getPartId());
            } else {
                List<PartSearchResult> similarResults = searchSimilarInBom(partB, BOM_A_TAG, 1);
                
                if (!similarResults.isEmpty() && similarResults.get(0).getScore() >= SIMILARITY_THRESHOLD) {
                    PartSearchResult bestMatch = similarResults.get(0);
                    VehiclePart matchingPartA = findByPartId(bomA, bestMatch.getPartId());
                    
                    if (matchingPartA != null && !matchedBomAPartIds.contains(matchingPartA.getPartId())) {
                        similarParts.add(new BomComparison.BomMatch(
                            matchingPartA, partB, bestMatch.getScore(), "SIMILAR"
                        ));
                        matchedBomAPartIds.add(matchingPartA.getPartId());
                    } else {
                        uniqueInBomB.add(partB);
                    }
                } else {
                    uniqueInBomB.add(partB);
                }
            }
        }

        List<VehiclePart> uniqueInBomA = new ArrayList<>();
        for (VehiclePart partA : bomA) {
            if (!matchedBomAPartIds.contains(partA.getPartId())) {
                uniqueInBomA.add(partA);
            }
        }

        similarParts.sort(Comparator.comparingDouble(BomComparison.BomMatch::getSimilarityScore));

        double similarityPercentage = calculateOverallSimilarity(
            bomA.size(), bomB.size(), exactMatches.size(), similarParts.size()
        );

        BomComparison.ComparisonSummary summary = new BomComparison.ComparisonSummary(
            bomA.size(),
            bomB.size(),
            exactMatches.size(),
            similarParts.size(),
            uniqueInBomA.size(),
            uniqueInBomB.size(),
            similarityPercentage
        );

        return new BomComparison(exactMatches, similarParts, uniqueInBomA, uniqueInBomB, summary);
    }

    public String storeBomWithTag(List<VehiclePart> parts, String bomTag) {
        String bomId = UUID.randomUUID().toString();
        
        for (VehiclePart part : parts) {
            String text = part.toEmbeddingText();
            Embedding embedding = embeddingService.getEmbeddingModel().embed(text).content();
            
            Metadata metadata = new Metadata();
            metadata.put("partId", part.getPartId());
            metadata.put("description", part.getDescription());
            metadata.put("bomTag", bomTag);
            metadata.put("bomId", bomId);
            
            TextSegment textSegment = TextSegment.from(text, metadata);
            
            String id = UUID.randomUUID().toString();
            vectorStore.add(id, embedding, textSegment);
        }
        
        return bomId;
    }

    private List<PartSearchResult> searchSimilarInBom(VehiclePart part, String bomTag, int limit) {
        String text = part.toEmbeddingText();
        Embedding queryEmbedding = embeddingService.getEmbeddingModel().embed(text).content();
        
        EmbeddingSearchRequest request = EmbeddingSearchRequest.builder()
            .queryEmbedding(queryEmbedding)
            .maxResults(limit * 10)
            .minScore(0.0)
            .build();
        
        EmbeddingSearchResult<TextSegment> result = vectorStore.search(request);
        
        List<PartSearchResult> filteredResults = new ArrayList<>();
        for (EmbeddingMatch<TextSegment> match : result.matches()) {
            TextSegment segment = match.embedded();
            String matchBomTag = segment.metadata().getString("bomTag");
            
            if (bomTag.equals(matchBomTag)) {
                String partId = segment.metadata().getString("partId");
                String description = segment.metadata().getString("description");
                
                filteredResults.add(new PartSearchResult(
                    partId, description, segment.text(), match.score()
                ));
                
                if (filteredResults.size() >= limit) {
                    break;
                }
            }
        }
        
        return filteredResults;
    }

    private VehiclePart findExactMatch(List<VehiclePart> parts, String partId) {
        return parts.stream()
            .filter(p -> p.getPartId().equals(partId))
            .findFirst()
            .orElse(null);
    }

    private VehiclePart findByPartId(List<VehiclePart> parts, String partId) {
        return parts.stream()
            .filter(p -> p.getPartId().equals(partId))
            .findFirst()
            .orElse(null);
    }

    private double calculateOverallSimilarity(int sizeA, int sizeB, int exactMatches, int similarMatches) {
        if (sizeA == 0 && sizeB == 0) return 100.0;
        if (sizeA == 0 || sizeB == 0) return 0.0;
        
        int totalParts = Math.max(sizeA, sizeB);
        double exactWeight = 1.0;
        double similarWeight = 0.7;
        
        double weightedMatches = (exactMatches * exactWeight) + (similarMatches * similarWeight);
        return (weightedMatches / totalParts) * 100.0;
    }

    public void clearBomData() {
        vectorStore.deleteAll();
    }
}
