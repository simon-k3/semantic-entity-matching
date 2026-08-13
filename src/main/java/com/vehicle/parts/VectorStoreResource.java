package com.vehicle.parts;

import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.List;
import java.util.Map;

@Path("/api/vector-store")
@Produces(MediaType.APPLICATION_JSON)
public class VectorStoreResource {

    @Inject
    PartParser partParser;

    @Inject
    VectorStoreService vectorStoreService;

    @POST
    @Path("/store")
    @Consumes(MediaType.TEXT_PLAIN)
    public Response storeEmbeddings(String jsonContent) {
        List<VehiclePart> parts = partParser.parseJson(jsonContent);
        List<String> ids = vectorStoreService.storePartEmbeddings(parts);
        return Response.ok(Map.of(
            "message", "Successfully stored " + ids.size() + " part embeddings",
            "ids", ids
        )).build();
    }

    @GET
    @Path("/search")
    public List<PartSearchResult> searchParts(
            @QueryParam("query") String query,
            @QueryParam("limit") @DefaultValue("10") int limit) {
        if (query == null || query.trim().isEmpty()) {
            throw new BadRequestException("Query parameter is required");
        }
        return vectorStoreService.searchSimilarParts(query, limit);
    }

    @DELETE
    @Path("/part/{partId}")
    public Response deletePart(@PathParam("partId") String partId) {
        vectorStoreService.deletePartEmbedding(partId);
        return Response.ok(Map.of(
            "message", "Successfully deleted embeddings for part: " + partId
        )).build();
    }

    @DELETE
    @Path("/clear")
    public Response clearAll() {
        vectorStoreService.clearAllEmbeddings();
        return Response.ok(Map.of(
            "message", "Successfully cleared all embeddings"
        )).build();
    }
}
