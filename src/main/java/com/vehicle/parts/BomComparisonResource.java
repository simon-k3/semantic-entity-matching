package com.vehicle.parts;

import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import org.jboss.resteasy.reactive.multipart.FileUpload;
import org.jboss.resteasy.reactive.RestForm;
import java.io.InputStream;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.IOException;
import jakarta.ws.rs.Path;
import java.nio.file.Paths;
import java.util.List;

@Path("/api/bom")
@Produces(MediaType.APPLICATION_JSON)
public class BomComparisonResource {

    @Inject
    PartParser partParser;

    @Inject
    BomComparisonService bomComparisonService;

    @POST
    @Path("/compare")
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    public BomComparison compareBoms(
        @RestForm("bomA") FileUpload bomA,
        @RestForm("bomB") FileUpload bomB,
        @RestForm("generateHtml") @DefaultValue("true") boolean generateHtml
    ) throws Exception {
        if (bomA == null || bomB == null) {
            throw new BadRequestException("Both bomA and bomB are required");
        }

        try (InputStream bomAStream = new FileInputStream(bomA.filePath().toFile());
             InputStream bomBStream = new FileInputStream(bomB.filePath().toFile())) {
            System.out.println("Parsing BOM A with parseBomJson...");
            List<VehiclePart> partsA = partParser.parseBomJson(bomAStream);
            System.out.println("Parsed " + partsA.size() + " parts from BOM A");
            
            System.out.println("Parsing BOM B with parseBomJson...");
            List<VehiclePart> partsB = partParser.parseBomJson(bomBStream);
            System.out.println("Parsed " + partsB.size() + " parts from BOM B");

            BomComparison comparison = bomComparisonService.compareBoms(partsA, partsB);
            
            if (generateHtml) {
                System.out.println("Generating HTML report...");
                saveHtmlReport(comparison);
            }
            
            return comparison;
        } catch (Exception e) {
            System.err.println("Error during BOM comparison: " + e.getMessage());
            e.printStackTrace();
            throw e;
        }
    }
    
    private void saveHtmlReport(BomComparison comparison) {
        try {
            String html = formatAsHtml(comparison);
            java.nio.file.Path outputPath = Paths.get("comparison-result.html");
            
            System.out.println("Writing HTML report to: " + outputPath.toAbsolutePath());
            System.out.println("HTML length: " + html.length() + " characters");
            
            try (FileWriter writer = new FileWriter(outputPath.toFile())) {
                writer.write(html);
                writer.flush();
                System.out.println("HTML report generated successfully: " + outputPath.toAbsolutePath());
            }
        } catch (Exception e) {
            System.err.println("Failed to write HTML report: " + e.getMessage());
            e.printStackTrace();
        }
    }

    @POST
    @Path("/compare/html")
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    @Produces(MediaType.TEXT_HTML)
    public String compareBomsHtml(
        @RestForm("bomA") FileUpload bomA,
        @RestForm("bomB") FileUpload bomB
    ) throws Exception {
        if (bomA == null || bomB == null) {
            throw new BadRequestException("Both bomA and bomB are required");
        }

        try (InputStream bomAStream = new FileInputStream(bomA.filePath().toFile());
             InputStream bomBStream = new FileInputStream(bomB.filePath().toFile())) {
            List<VehiclePart> partsA = partParser.parseBomJson(bomAStream);
            List<VehiclePart> partsB = partParser.parseBomJson(bomBStream);

            BomComparison comparison = bomComparisonService.compareBoms(partsA, partsB);
            return formatAsHtml(comparison);
        }
    }

    @POST
    @Path("/compare/markdown")
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    @Produces(MediaType.TEXT_PLAIN)
    public String compareBomsMarkdown(
        @RestForm("bomA") FileUpload bomA,
        @RestForm("bomB") FileUpload bomB
    ) throws Exception {
        if (bomA == null || bomB == null) {
            throw new BadRequestException("Both bomA and bomB are required");
        }

        try (InputStream bomAStream = new FileInputStream(bomA.filePath().toFile());
             InputStream bomBStream = new FileInputStream(bomB.filePath().toFile())) {
            List<VehiclePart> partsA = partParser.parseBomJson(bomAStream);
            List<VehiclePart> partsB = partParser.parseBomJson(bomBStream);

            BomComparison comparison = bomComparisonService.compareBoms(partsA, partsB);
            return formatAsMarkdown(comparison);
        }
    }

    @DELETE
    @Path("/clear")
    public void clearBomData() {
        bomComparisonService.clearBomData();
    }

    private String formatAsHtml(BomComparison comparison) {
        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html><html><head><meta charset='UTF-8'>");
        html.append("<style>body{font-family:Arial,sans-serif;margin:20px;} ");
        html.append("table{border-collapse:collapse;width:100%;margin:20px 0;} ");
        html.append("th,td{border:1px solid #ddd;padding:12px;text-align:left;} ");
        html.append("th{background-color:#4CAF50;color:white;} ");
        html.append("tr:nth-child(even){background-color:#f2f2f2;} ");
        html.append(".summary{background-color:#e7f3ff;padding:15px;border-radius:5px;margin:20px 0;} ");
        html.append(".exact{background-color:#d4edda;} ");
        html.append(".similar{background-color:#fff3cd;} ");
        html.append(".unique{background-color:#f8d7da;} ");
        html.append("h1{color:#333;} h2{color:#555;margin-top:30px;}</style></head><body>");
        
        html.append("<h1>BOM Comparison Report</h1>");
        
        BomComparison.ComparisonSummary summary = comparison.getSummary();
        html.append("<div class='summary'>");
        html.append("<h2>Summary</h2>");
        html.append("<p><strong>Total Parts in BOM A:</strong> ").append(summary.getTotalPartsInBomA()).append("</p>");
        html.append("<p><strong>Total Parts in BOM B:</strong> ").append(summary.getTotalPartsInBomB()).append("</p>");
        html.append("<p><strong>Exact Matches:</strong> ").append(summary.getExactMatchCount()).append("</p>");
        html.append("<p><strong>Similar Matches:</strong> ").append(summary.getSimilarMatchCount()).append("</p>");
        html.append("<p><strong>Unique in BOM A:</strong> ").append(summary.getUniqueInBomACount()).append("</p>");
        html.append("<p><strong>Unique in BOM B:</strong> ").append(summary.getUniqueInBomBCount()).append("</p>");
        html.append("<p><strong>Overall Similarity:</strong> ").append(String.format("%.2f%%", summary.getOverallSimilarityPercentage())).append("</p>");
        html.append("</div>");
        
        if (!comparison.getExactMatches().isEmpty()) {
            html.append("<h2>Exact Matches (").append(comparison.getExactMatches().size()).append(")</h2>");
            html.append("<table><tr><th>Part ID (A)</th><th>Description (A)</th><th>SFC (A)</th><th>Path (A)</th><th>Part ID (B)</th><th>Description (B)</th><th>SFC (B)</th><th>Path (B)</th><th>Score</th></tr>");
            for (BomComparison.BomMatch match : comparison.getExactMatches()) {
                html.append("<tr class='exact'>");
                html.append("<td>").append(escapeHtml(match.getPartInBomA().getPartId())).append("</td>");
                html.append("<td>").append(escapeHtml(match.getPartInBomA().getDescription())).append("</td>");
                html.append("<td>").append(escapeHtml(match.getPartInBomA().getSfc())).append("</td>");
                html.append("<td>").append(escapeHtml(match.getPartInBomA().getPath())).append("</td>");
                html.append("<td>").append(escapeHtml(match.getPartInBomB().getPartId())).append("</td>");
                html.append("<td>").append(escapeHtml(match.getPartInBomB().getDescription())).append("</td>");
                html.append("<td>").append(escapeHtml(match.getPartInBomB().getSfc())).append("</td>");
                html.append("<td>").append(escapeHtml(match.getPartInBomB().getPath())).append("</td>");
                html.append("<td>").append(String.format("%.2f", match.getSimilarityScore())).append("</td>");
                html.append("</tr>");
            }
            html.append("</table>");
        }
        
        if (!comparison.getSimilarParts().isEmpty()) {
            html.append("<h2>Similar Parts (").append(comparison.getSimilarParts().size()).append(")</h2>");
            html.append("<table><tr><th>Part ID (A)</th><th>Description (A)</th><th>SFC (A)</th><th>Path (A)</th><th>Part ID (B)</th><th>Description (B)</th><th>SFC (B)</th><th>Path (B)</th><th>Score</th></tr>");
            for (BomComparison.BomMatch match : comparison.getSimilarParts()) {
                html.append("<tr class='similar'>");
                html.append("<td>").append(escapeHtml(match.getPartInBomA().getPartId())).append("</td>");
                html.append("<td>").append(escapeHtml(match.getPartInBomA().getDescription())).append("</td>");
                html.append("<td>").append(escapeHtml(match.getPartInBomA().getSfc())).append("</td>");
                html.append("<td>").append(escapeHtml(match.getPartInBomA().getPath())).append("</td>");
                html.append("<td>").append(escapeHtml(match.getPartInBomB().getPartId())).append("</td>");
                html.append("<td>").append(escapeHtml(match.getPartInBomB().getDescription())).append("</td>");
                html.append("<td>").append(escapeHtml(match.getPartInBomB().getSfc())).append("</td>");
                html.append("<td>").append(escapeHtml(match.getPartInBomB().getPath())).append("</td>");
                html.append("<td>").append(String.format("%.2f", match.getSimilarityScore())).append("</td>");
                html.append("</tr>");
            }
            html.append("</table>");
        }
        
        if (!comparison.getUniqueInBomA().isEmpty()) {
            html.append("<h2>Unique in BOM A (").append(comparison.getUniqueInBomA().size()).append(")</h2>");
            html.append("<table><tr><th>Part ID</th><th>Description</th><th>SFC</th><th>Path</th></tr>");
            for (VehiclePart part : comparison.getUniqueInBomA()) {
                html.append("<tr class='unique'>");
                html.append("<td>").append(escapeHtml(part.getPartId())).append("</td>");
                html.append("<td>").append(escapeHtml(part.getDescription())).append("</td>");
                html.append("<td>").append(escapeHtml(part.getSfc())).append("</td>");
                html.append("<td>").append(escapeHtml(part.getPath())).append("</td>");
                html.append("</tr>");
            }
            html.append("</table>");
        }
        
        if (!comparison.getUniqueInBomB().isEmpty()) {
            html.append("<h2>Unique in BOM B (").append(comparison.getUniqueInBomB().size()).append(")</h2>");
            html.append("<table><tr><th>Part ID</th><th>Description</th><th>SFC</th><th>Path</th></tr>");
            for (VehiclePart part : comparison.getUniqueInBomB()) {
                html.append("<tr class='unique'>");
                html.append("<td>").append(escapeHtml(part.getPartId())).append("</td>");
                html.append("<td>").append(escapeHtml(part.getDescription())).append("</td>");
                html.append("<td>").append(escapeHtml(part.getSfc())).append("</td>");
                html.append("<td>").append(escapeHtml(part.getPath())).append("</td>");
                html.append("</tr>");
            }
            html.append("</table>");
        }
        
        html.append("</body></html>");
        return html.toString();
    }

    private String formatAsMarkdown(BomComparison comparison) {
        StringBuilder md = new StringBuilder();
        md.append("# BOM Comparison Report\n\n");
        
        BomComparison.ComparisonSummary summary = comparison.getSummary();
        md.append("## Summary\n\n");
        md.append("| Metric | Value |\n");
        md.append("|--------|-------|\n");
        md.append("| Total Parts in BOM A | ").append(summary.getTotalPartsInBomA()).append(" |\n");
        md.append("| Total Parts in BOM B | ").append(summary.getTotalPartsInBomB()).append(" |\n");
        md.append("| Exact Matches | ").append(summary.getExactMatchCount()).append(" |\n");
        md.append("| Similar Matches | ").append(summary.getSimilarMatchCount()).append(" |\n");
        md.append("| Unique in BOM A | ").append(summary.getUniqueInBomACount()).append(" |\n");
        md.append("| Unique in BOM B | ").append(summary.getUniqueInBomBCount()).append(" |\n");
        md.append("| Overall Similarity | ").append(String.format("%.2f%%", summary.getOverallSimilarityPercentage())).append(" |\n\n");
        
        if (!comparison.getExactMatches().isEmpty()) {
            md.append("## Exact Matches (").append(comparison.getExactMatches().size()).append(")\n\n");
            md.append("| Part ID (A) | Description (A) | SFC (A) | Path (A) | Part ID (B) | Description (B) | SFC (B) | Path (B) | Score |\n");
            md.append("|-------------|-----------------|---------|----------|-------------|-----------------|---------|----------|-------|\n");
            for (BomComparison.BomMatch match : comparison.getExactMatches()) {
                md.append("| ").append(escapeMd(match.getPartInBomA().getPartId())).append(" | ");
                md.append(escapeMd(match.getPartInBomA().getDescription())).append(" | ");
                md.append(escapeMd(match.getPartInBomA().getSfc())).append(" | ");
                md.append(escapeMd(match.getPartInBomA().getPath())).append(" | ");
                md.append(escapeMd(match.getPartInBomB().getPartId())).append(" | ");
                md.append(escapeMd(match.getPartInBomB().getDescription())).append(" | ");
                md.append(escapeMd(match.getPartInBomB().getSfc())).append(" | ");
                md.append(escapeMd(match.getPartInBomB().getPath())).append(" | ");
                md.append(String.format("%.2f", match.getSimilarityScore())).append(" |\n");
            }
            md.append("\n");
        }
        
        if (!comparison.getSimilarParts().isEmpty()) {
            md.append("## Similar Parts (").append(comparison.getSimilarParts().size()).append(")\n\n");
            md.append("| Part ID (A) | Description (A) | SFC (A) | Path (A) | Part ID (B) | Description (B) | SFC (B) | Path (B) | Score |\n");
            md.append("|-------------|-----------------|---------|----------|-------------|-----------------|---------|----------|-------|\n");
            for (BomComparison.BomMatch match : comparison.getSimilarParts()) {
                md.append("| ").append(escapeMd(match.getPartInBomA().getPartId())).append(" | ");
                md.append(escapeMd(match.getPartInBomA().getDescription())).append(" | ");
                md.append(escapeMd(match.getPartInBomA().getSfc())).append(" | ");
                md.append(escapeMd(match.getPartInBomA().getPath())).append(" | ");
                md.append(escapeMd(match.getPartInBomB().getPartId())).append(" | ");
                md.append(escapeMd(match.getPartInBomB().getDescription())).append(" | ");
                md.append(escapeMd(match.getPartInBomB().getSfc())).append(" | ");
                md.append(escapeMd(match.getPartInBomB().getPath())).append(" | ");
                md.append(String.format("%.2f", match.getSimilarityScore())).append(" |\n");
            }
            md.append("\n");
        }
        
        if (!comparison.getUniqueInBomA().isEmpty()) {
            md.append("## Unique in BOM A (").append(comparison.getUniqueInBomA().size()).append(")\n\n");
            md.append("| Part ID | Description | SFC | Path |\n");
            md.append("|---------|-------------|-----|------|\n");
            for (VehiclePart part : comparison.getUniqueInBomA()) {
                md.append("| ").append(escapeMd(part.getPartId())).append(" | ");
                md.append(escapeMd(part.getDescription())).append(" | ");
                md.append(escapeMd(part.getSfc())).append(" | ");
                md.append(escapeMd(part.getPath())).append(" |\n");
            }
            md.append("\n");
        }
        
        if (!comparison.getUniqueInBomB().isEmpty()) {
            md.append("## Unique in BOM B (").append(comparison.getUniqueInBomB().size()).append(")\n\n");
            md.append("| Part ID | Description | SFC | Path |\n");
            md.append("|---------|-------------|-----|------|\n");
            for (VehiclePart part : comparison.getUniqueInBomB()) {
                md.append("| ").append(escapeMd(part.getPartId())).append(" | ");
                md.append(escapeMd(part.getDescription())).append(" | ");
                md.append(escapeMd(part.getSfc())).append(" | ");
                md.append(escapeMd(part.getPath())).append(" |\n");
            }
            md.append("\n");
        }
        
        return md.toString();
    }

    private String escapeHtml(String str) {
        if (str == null) return "";
        return str.replace("&", "&amp;")
                  .replace("<", "&lt;")
                  .replace(">", "&gt;")
                  .replace("\"", "&quot;")
                  .replace("'", "&#39;");
    }

    private String escapeMd(String str) {
        if (str == null) return "";
        return str.replace("|", "\\|");
    }
}
