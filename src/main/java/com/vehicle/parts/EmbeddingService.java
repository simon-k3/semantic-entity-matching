package com.vehicle.parts;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.embedding.onnx.allminilml6v2.AllMiniLmL6V2EmbeddingModel;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class EmbeddingService {

    private EmbeddingModel embeddingModel;

    @PostConstruct
    void init() {
        this.embeddingModel = new AllMiniLmL6V2EmbeddingModel();
    }

    public EmbeddingModel getEmbeddingModel() {
        return embeddingModel;
    }

    public List<PartEmbedding> generateEmbeddings(List<VehiclePart> parts) {
        List<PartEmbedding> embeddings = new ArrayList<>();
        
        for (VehiclePart part : parts) {
            String text = part.toEmbeddingText();
            Embedding embedding = embeddingModel.embed(text).content();
            
            List<Float> vector = new ArrayList<>();
            for (int i = 0; i < embedding.dimension(); i++) {
                vector.add(embedding.vector()[i]);
            }
            
            embeddings.add(new PartEmbedding(part.getPartId(), text, vector));
        }
        
        return embeddings;
    }
}
