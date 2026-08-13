package com.vehicle.parts;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@ApplicationScoped
public class PartParser {
    
    private static final Pattern PART_ID_PATTERN = Pattern.compile("\"partId\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern DESCRIPTION_PATTERN = Pattern.compile("\"description\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern SFC_PATTERN = Pattern.compile("\"sfc\"\\s*:\\s*\"([^\"]+)\"");

    public List<VehiclePart> parseJson(InputStream in) {
        List<VehiclePart> parts = new ArrayList<>();
        
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in))) {
            String line;
            String currentPartId = null;
            String currentDescription = null;
            String currentSfc = null;
            
            while ((line = reader.readLine()) != null) {
                String trimmedLine = line.trim();
                
                if (trimmedLine.contains("{") && !trimmedLine.contains("\"")) {
                    currentPartId = null;
                    currentDescription = null;
                    currentSfc = null;
                    continue;
                }
                
                if (trimmedLine.contains("}") && !trimmedLine.contains("\"")) {
                    if (currentPartId != null && currentDescription != null) {
                        parts.add(new VehiclePart(currentPartId, currentDescription, currentSfc));
                        currentPartId = null;
                        currentDescription = null;
                        currentSfc = null;
                    }
                    continue;
                }
                
                if (trimmedLine.contains("[") || trimmedLine.contains("]")) {
                    continue;
                }
                
                Matcher partIdMatcher = PART_ID_PATTERN.matcher(trimmedLine);
                if (partIdMatcher.find()) {
                    currentPartId = partIdMatcher.group(1);
                    continue;
                }
                
                Matcher descriptionMatcher = DESCRIPTION_PATTERN.matcher(trimmedLine);
                if (descriptionMatcher.find()) {
                    currentDescription = descriptionMatcher.group(1);
                    continue;
                }
                
                Matcher sfcMatcher = SFC_PATTERN.matcher(trimmedLine);
                if (sfcMatcher.find()) {
                    currentSfc = sfcMatcher.group(1);
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Error parsing JSON content", e);
        }
        
        return parts;
    }

    public List<VehiclePart> parseJson(String jsonContent) {
        return parseJson(new java.io.ByteArrayInputStream(jsonContent.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    public List<VehiclePart> parseBomJson(InputStream in) {
        List<VehiclePart> parts = new ArrayList<>();
        ObjectMapper mapper = new ObjectMapper();
        
        try {
            JsonNode root = mapper.readTree(in);
            JsonNode equipments = root.path("data").path("equipments");
            
            if (equipments.isArray()) {
                for (JsonNode equipment : equipments) {
                    JsonNode sceBomItems = equipment.path("sceBomItems");
                    if (sceBomItems.isArray()) {
                        for (JsonNode item : sceBomItems) {
                            parseBomItemRecursive(item, "", parts);
                        }
                    }
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Error parsing BOM JSON content", e);
        }
        
        return parts;
    }

    public List<VehiclePart> parseBomJson(String jsonContent) {
        return parseBomJson(new java.io.ByteArrayInputStream(jsonContent.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    private void parseBomItemRecursive(JsonNode item, String parentPath, List<VehiclePart> parts) {
        String partId = item.path("partId").asText(null);
        String description = item.path("description").asText(null);
        JsonNode sfcNode = item.path("sfc");
        String sfc = sfcNode.isNull() ? null : sfcNode.asText(null);
        
        if (partId != null && description != null) {
            String currentPath = parentPath.isEmpty() ? null : parentPath;
            VehiclePart part = new VehiclePart(partId, description, sfc, currentPath);
            parts.add(part);
            
            // Build path for children
            String newPath = buildPath(parentPath, partId, description, sfc);
            
            // Process children
            JsonNode sceBomItems = item.path("sceBomItems");
            if (sceBomItems.isArray()) {
                for (JsonNode childItem : sceBomItems) {
                    parseBomItemRecursive(childItem, newPath, parts);
                }
            }
        }
    }

    private String buildPath(String parentPath, String partId, String description, String sfc) {
        String pathSegment = String.format("(partId: %s, description: %s, sfc: %s)", 
                                          partId, description, sfc);
        if (parentPath == null || parentPath.isEmpty()) {
            return pathSegment;
        }
        return parentPath + "/" + pathSegment;
    }
}
