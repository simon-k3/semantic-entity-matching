package com.vehicle.parts;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@ApplicationScoped
public class PartPairBuilder {

    private static final Pattern PATH_SEGMENT_PATTERN = Pattern.compile("\\(partId:");

    @Inject
    PartParser partParser;

    @ConfigProperty(name = "pair.builder.require-same-sfc", defaultValue = "false")
    boolean requireSameSfcByDefault;

    @ConfigProperty(name = "pair.builder.matching-path-depth", defaultValue = "3")
    int matchingPathDepth;

    public List<PartPair> buildPairs(InputStream bomAStream, InputStream bomBStream) {
        return buildPairs(bomAStream, bomBStream, requireSameSfcByDefault);
    }

    public List<PartPair> buildPairs(InputStream bomAStream, InputStream bomBStream, boolean requireSameSfc) {
        List<VehiclePart> bomA = partParser.parseBomJson(bomAStream);
        List<VehiclePart> bomB = partParser.parseBomJson(bomBStream);
        return buildPairs(bomA, bomB, requireSameSfc);
    }

    public List<PartPair> buildPairs(List<VehiclePart> bomA, List<VehiclePart> bomB) {
        return buildPairs(bomA, bomB, requireSameSfcByDefault);
    }

    public List<PartPair> buildPairs(List<VehiclePart> bomA, List<VehiclePart> bomB, boolean requireSameSfc) {
        if (bomA == null || bomB == null) {
            throw new IllegalArgumentException("Both bomA and bomB must be provided");
        }

        List<PartPair> pairs = new ArrayList<>();

        for (VehiclePart partInBomA : bomA) {
            if (partInBomA == null) {
                continue;
            }
            String topParentsA = extractMatchingPathSegments(partInBomA, matchingPathDepth);

            for (VehiclePart partInBomB : bomB) {
                if (partInBomB == null) {
                    continue;
                }

                if (Objects.equals(partInBomA.getPartId(), partInBomB.getPartId())) {
                    continue;
                }

                String topParentsB = extractMatchingPathSegments(partInBomB, matchingPathDepth);
                if (!Objects.equals(topParentsA, topParentsB)) {
                    continue;
                }

                if (requireSameSfc && !Objects.equals(partInBomA.getSfc(), partInBomB.getSfc())) {
                    continue;
                }

                pairs.add(new PartPair(partInBomA, partInBomB));
            }
        }

        return pairs;
    }

    private String extractMatchingPathSegments(VehiclePart part, int depth) {
        String path = part.getPath();
        if (path == null || path.isBlank() || depth <= 0) {
            return null; // Top-level elements
        }

        // path contains segments separated by /
        // segment format: (partId: XYZ, description: ...)
        String[] segments = path.split("/");
        
        StringBuilder result = new StringBuilder();
        int segmentsToExtract = Math.min(segments.length, depth);
        
        for (int i = 0; i < segmentsToExtract; i++) {
            if (i > 0) {
                result.append("/");
            }
            result.append(extractIdFromSegment(segments[i]));
        }
        
        return result.toString();
    }

    private String extractIdFromSegment(String segment) {
        int start = segment.indexOf("(partId: ");
        if (start == -1) return "";
        int end = segment.indexOf(",", start);
        if (end == -1) return "";
        return segment.substring(start + 9, end).trim();
    }
}
