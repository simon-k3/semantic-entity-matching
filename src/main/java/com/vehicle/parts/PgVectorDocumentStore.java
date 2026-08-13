package com.vehicle.parts;

import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingSearchResult;
import dev.langchain4j.store.embedding.EmbeddingStore;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import javax.sql.DataSource;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
public class PgVectorDocumentStore implements EmbeddingStore<TextSegment> {

    private final DataSource dataSource;
    private final String tableName;
    private final int dimension;

    public PgVectorDocumentStore(
            DataSource dataSource,
            @ConfigProperty(name = "pgvector.table.name", defaultValue = "part_embeddings") String tableName,
            @ConfigProperty(name = "pgvector.dimension", defaultValue = "384") int dimension) {
        this.dataSource = dataSource;
        this.tableName = tableName;
        this.dimension = dimension;
        initializeTable();
    }

    private void initializeTable() {
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            
            stmt.execute("CREATE EXTENSION IF NOT EXISTS vector");
            
            stmt.execute(String.format(
                "CREATE TABLE IF NOT EXISTS %s (" +
                "id UUID PRIMARY KEY, " +
                "part_id TEXT, " +
                "content TEXT, " +
                "metadata JSONB, " +
                "embedding vector(%d)" +
                ")", tableName, dimension));
            
            stmt.execute(String.format(
                "CREATE INDEX IF NOT EXISTS %s_embedding_idx ON %s " +
                "USING ivfflat (embedding vector_cosine_ops) WITH (lists = 100)",
                tableName, tableName));
                
        } catch (SQLException e) {
            throw new RuntimeException("Failed to initialize pgvector table", e);
        }
    }

    @Override
    public String add(Embedding embedding) {
        return add(embedding, null);
    }

    @Override
    public void add(String id, Embedding embedding) {
        add(id, embedding, null);
    }

    @Override
    public String add(Embedding embedding, TextSegment textSegment) {
        String id = UUID.randomUUID().toString();
        add(id, embedding, textSegment);
        return id;
    }

    public void add(String id, Embedding embedding, TextSegment textSegment) {
        String sql = String.format(
            "INSERT INTO %s (id, part_id, content, metadata, embedding) VALUES (?, ?, ?, ?::jsonb, ?::vector) " +
            "ON CONFLICT (id) DO UPDATE SET " +
            "part_id = EXCLUDED.part_id, " +
            "content = EXCLUDED.content, " +
            "metadata = EXCLUDED.metadata, " +
            "embedding = EXCLUDED.embedding",
            tableName);

        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setObject(1, UUID.fromString(id));
            
            String partId = null;
            String content = null;
            String metadata = null;
            
            if (textSegment != null) {
                content = textSegment.text();
                if (textSegment.metadata() != null) {
                    partId = textSegment.metadata().getString("partId");
                    metadata = convertMetadataToJson(textSegment.metadata());
                }
            }
            
            stmt.setString(2, partId);
            stmt.setString(3, content);
            stmt.setString(4, metadata);
            stmt.setString(5, toVectorString(embedding));
            
            stmt.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to add embedding", e);
        }
    }

    @Override
    public List<String> addAll(List<Embedding> embeddings) {
        List<String> ids = new ArrayList<>();
        for (Embedding embedding : embeddings) {
            ids.add(add(embedding));
        }
        return ids;
    }

    @Override
    public List<String> addAll(List<Embedding> embeddings, List<TextSegment> textSegments) {
        if (embeddings.size() != textSegments.size()) {
            throw new IllegalArgumentException("Number of embeddings must match number of text segments");
        }
        
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < embeddings.size(); i++) {
            ids.add(add(embeddings.get(i), textSegments.get(i)));
        }
        return ids;
    }

    @Override
    public EmbeddingSearchResult<TextSegment> search(EmbeddingSearchRequest request) {
        String sql = String.format(
            "SELECT id, part_id, content, metadata, embedding, " +
            "1 - (embedding <=> ?::vector) as score " +
            "FROM %s " +
            "ORDER BY embedding <=> ?::vector " +
            "LIMIT ?",
            tableName);

        List<EmbeddingMatch<TextSegment>> matches = new ArrayList<>();
        
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            String vectorStr = toVectorString(request.queryEmbedding());
            stmt.setString(1, vectorStr);
            stmt.setString(2, vectorStr);
            stmt.setInt(3, request.maxResults());
            
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    String id = rs.getString("id");
                    String partId = rs.getString("part_id");
                    String content = rs.getString("content");
                    String metadataJson = rs.getString("metadata");
                    double score = rs.getDouble("score");
                    
                    Metadata metadata = new Metadata();
                    if (metadataJson != null && !metadataJson.isEmpty()) {
                        metadata = parseMetadataFromJson(metadataJson);
                    }
                    
                    if (partId != null) {
                        metadata.put("partId", partId);
                    }
                    
                    TextSegment textSegment = TextSegment.from(content, metadata);
                    
                    Embedding embedding = new Embedding(parseVector(rs.getString("embedding")));
                    
                    matches.add(new EmbeddingMatch<>(score, id, embedding, textSegment));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to search embeddings", e);
        }
        
        return new EmbeddingSearchResult<>(matches);
    }

    public void deleteByPartId(String partId) {
        String sql = String.format("DELETE FROM %s WHERE part_id = ?", tableName);
        
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, partId);
            stmt.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to delete embeddings for part: " + partId, e);
        }
    }

    public void deleteAll() {
        String sql = String.format("TRUNCATE TABLE %s", tableName);
        
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(sql);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to delete all embeddings", e);
        }
    }

    private String toVectorString(Embedding embedding) {
        StringBuilder sb = new StringBuilder("[");
        float[] vector = embedding.vector();
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) sb.append(",");
            sb.append(vector[i]);
        }
        sb.append("]");
        return sb.toString();
    }

    private float[] parseVector(String vectorStr) {
        vectorStr = vectorStr.substring(1, vectorStr.length() - 1);
        String[] parts = vectorStr.split(",");
        float[] vector = new float[parts.length];
        for (int i = 0; i < parts.length; i++) {
            vector[i] = Float.parseFloat(parts[i].trim());
        }
        return vector;
    }

    private String convertMetadataToJson(Metadata metadata) {
        if (metadata == null || metadata.toMap().isEmpty()) {
            return null;
        }
        StringBuilder json = new StringBuilder("{");
        boolean first = true;
        for (String key : metadata.toMap().keySet()) {
            if (!first) json.append(",");
            first = false;
            Object value = metadata.get(key);
            json.append("\"").append(escapeJson(key)).append("\":");
            if (value instanceof String) {
                json.append("\"").append(escapeJson(value.toString())).append("\"");
            } else if (value instanceof Number || value instanceof Boolean) {
                json.append(value);
            } else {
                json.append("\"").append(escapeJson(value != null ? value.toString() : "")).append("\"");
            }
        }
        json.append("}");
        return json.toString();
    }

    private String escapeJson(String str) {
        if (str == null) return "";
        return str.replace("\\", "\\\\")
                  .replace("\"", "\\\"")
                  .replace("\b", "\\b")
                  .replace("\f", "\\f")
                  .replace("\n", "\\n")
                  .replace("\r", "\\r")
                  .replace("\t", "\\t");
    }

    private Metadata parseMetadataFromJson(String json) {
        if (json == null || json.isEmpty() || json.equals("{}")) {
            return new Metadata();
        }
        Metadata metadata = new Metadata();
        json = json.trim();
        if (json.startsWith("{")) json = json.substring(1);
        if (json.endsWith("}")) json = json.substring(0, json.length() - 1);
        
        String[] pairs = json.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)");
        for (String pair : pairs) {
            String[] keyValue = pair.split(":", 2);
            if (keyValue.length == 2) {
                String key = keyValue[0].trim().replaceAll("^\"|\"$", "");
                String value = keyValue[1].trim().replaceAll("^\"|\"$", "");
                metadata.put(key, value);
            }
        }
        return metadata;
    }
}
