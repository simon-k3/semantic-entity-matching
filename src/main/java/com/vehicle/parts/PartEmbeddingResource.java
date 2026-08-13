package com.vehicle.parts;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import java.util.List;

@Path("/api/embeddings")
public class PartEmbeddingResource {

    @Inject
    PartParser partParser;

    @Inject
    EmbeddingService embeddingService;

    @POST
    @Consumes(MediaType.TEXT_PLAIN)
    @Produces(MediaType.APPLICATION_JSON)
    public List<PartEmbedding> generateEmbeddings(String jsonContent) {
        List<VehiclePart> parts = partParser.parseJson(jsonContent);
        return embeddingService.generateEmbeddings(parts);
    }
}
