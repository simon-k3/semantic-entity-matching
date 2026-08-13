package com.vehicle.parts;

import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingSearchResult;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
public class VectorStoreService {

    @Inject
    PgVectorDocumentStore vectorStore;

    @Inject
    EmbeddingService embeddingService;

    public List<String> storePartEmbeddings(List<VehiclePart> parts) {
        List<String> ids = new ArrayList<>();
        
        for (VehiclePart part : parts) {
            String text = part.toEmbeddingText();
            Embedding embedding = embeddingService.getEmbeddingModel().embed(text).content();
            
            Metadata metadata = new Metadata();
            metadata.put("partId", part.getPartId());
            metadata.put("description", part.getDescription());
            if (part.getSfc() != null) {
                metadata.put("sfc", part.getSfc());
            }
            if (part.getPath() != null) {
                metadata.put("path", part.getPath());
            }
            
            TextSegment textSegment = TextSegment.from(text, metadata);
            
            String id = UUID.randomUUID().toString();
            vectorStore.add(id, embedding, textSegment);
            ids.add(id);
        }
        
        return ids;
    }

    public List<PartSearchResult> searchSimilarParts(String query, int maxResults) {
        Embedding queryEmbedding = embeddingService.getEmbeddingModel().embed(query).content();
        
        EmbeddingSearchRequest request = EmbeddingSearchRequest.builder()
            .queryEmbedding(queryEmbedding)
            .maxResults(maxResults)
            .minScore(0.0)
            .build();
        
        EmbeddingSearchResult<TextSegment> result = vectorStore.search(request);
        
        List<PartSearchResult> searchResults = new ArrayList<>();
        for (EmbeddingMatch<TextSegment> match : result.matches()) {
            TextSegment segment = match.embedded();
            String partId = segment.metadata().getString("partId");
            String description = segment.metadata().getString("description");
            
            searchResults.add(new PartSearchResult(
                partId,
                description,
                segment.text(),
                match.score()
            ));
        }
        
        return searchResults;
    }

    public void deletePartEmbedding(String partId) {
        vectorStore.deleteByPartId(partId);
    }

    public void clearAllEmbeddings() {
        vectorStore.deleteAll();
    }
}
