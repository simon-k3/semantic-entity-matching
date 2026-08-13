package com.vehicle.parts;

import java.util.List;

public class BomComparison {
    private List<BomMatch> exactMatches;
    private List<BomMatch> similarParts;
    private List<VehiclePart> uniqueInBomA;
    private List<VehiclePart> uniqueInBomB;
    private ComparisonSummary summary;

    public BomComparison() {
    }

    public BomComparison(List<BomMatch> exactMatches, List<BomMatch> similarParts, 
                         List<VehiclePart> uniqueInBomA, List<VehiclePart> uniqueInBomB,
                         ComparisonSummary summary) {
        this.exactMatches = exactMatches;
        this.similarParts = similarParts;
        this.uniqueInBomA = uniqueInBomA;
        this.uniqueInBomB = uniqueInBomB;
        this.summary = summary;
    }

    public List<BomMatch> getExactMatches() {
        return exactMatches;
    }

    public void setExactMatches(List<BomMatch> exactMatches) {
        this.exactMatches = exactMatches;
    }

    public List<BomMatch> getSimilarParts() {
        return similarParts;
    }

    public void setSimilarParts(List<BomMatch> similarParts) {
        this.similarParts = similarParts;
    }

    public List<VehiclePart> getUniqueInBomA() {
        return uniqueInBomA;
    }

    public void setUniqueInBomA(List<VehiclePart> uniqueInBomA) {
        this.uniqueInBomA = uniqueInBomA;
    }

    public List<VehiclePart> getUniqueInBomB() {
        return uniqueInBomB;
    }

    public void setUniqueInBomB(List<VehiclePart> uniqueInBomB) {
        this.uniqueInBomB = uniqueInBomB;
    }

    public ComparisonSummary getSummary() {
        return summary;
    }

    public void setSummary(ComparisonSummary summary) {
        this.summary = summary;
    }

    public static class BomMatch {
        private VehiclePart partInBomA;
        private VehiclePart partInBomB;
        private double similarityScore;
        private String matchType;

        public BomMatch() {
        }

        public BomMatch(VehiclePart partInBomA, VehiclePart partInBomB, 
                       double similarityScore, String matchType) {
            this.partInBomA = partInBomA;
            this.partInBomB = partInBomB;
            this.similarityScore = similarityScore;
            this.matchType = matchType;
        }

        public VehiclePart getPartInBomA() {
            return partInBomA;
        }

        public void setPartInBomA(VehiclePart partInBomA) {
            this.partInBomA = partInBomA;
        }

        public VehiclePart getPartInBomB() {
            return partInBomB;
        }

        public void setPartInBomB(VehiclePart partInBomB) {
            this.partInBomB = partInBomB;
        }

        public double getSimilarityScore() {
            return similarityScore;
        }

        public void setSimilarityScore(double similarityScore) {
            this.similarityScore = similarityScore;
        }

        public String getMatchType() {
            return matchType;
        }

        public void setMatchType(String matchType) {
            this.matchType = matchType;
        }
    }

    public static class ComparisonSummary {
        private int totalPartsInBomA;
        private int totalPartsInBomB;
        private int exactMatchCount;
        private int similarMatchCount;
        private int uniqueInBomACount;
        private int uniqueInBomBCount;
        private double overallSimilarityPercentage;

        public ComparisonSummary() {
        }

        public ComparisonSummary(int totalPartsInBomA, int totalPartsInBomB, 
                                int exactMatchCount, int similarMatchCount,
                                int uniqueInBomACount, int uniqueInBomBCount,
                                double overallSimilarityPercentage) {
            this.totalPartsInBomA = totalPartsInBomA;
            this.totalPartsInBomB = totalPartsInBomB;
            this.exactMatchCount = exactMatchCount;
            this.similarMatchCount = similarMatchCount;
            this.uniqueInBomACount = uniqueInBomACount;
            this.uniqueInBomBCount = uniqueInBomBCount;
            this.overallSimilarityPercentage = overallSimilarityPercentage;
        }

        public int getTotalPartsInBomA() {
            return totalPartsInBomA;
        }

        public void setTotalPartsInBomA(int totalPartsInBomA) {
            this.totalPartsInBomA = totalPartsInBomA;
        }

        public int getTotalPartsInBomB() {
            return totalPartsInBomB;
        }

        public void setTotalPartsInBomB(int totalPartsInBomB) {
            this.totalPartsInBomB = totalPartsInBomB;
        }

        public int getExactMatchCount() {
            return exactMatchCount;
        }

        public void setExactMatchCount(int exactMatchCount) {
            this.exactMatchCount = exactMatchCount;
        }

        public int getSimilarMatchCount() {
            return similarMatchCount;
        }

        public void setSimilarMatchCount(int similarMatchCount) {
            this.similarMatchCount = similarMatchCount;
        }

        public int getUniqueInBomACount() {
            return uniqueInBomACount;
        }

        public void setUniqueInBomACount(int uniqueInBomACount) {
            this.uniqueInBomACount = uniqueInBomACount;
        }

        public int getUniqueInBomBCount() {
            return uniqueInBomBCount;
        }

        public void setUniqueInBomBCount(int uniqueInBomBCount) {
            this.uniqueInBomBCount = uniqueInBomBCount;
        }

        public double getOverallSimilarityPercentage() {
            return overallSimilarityPercentage;
        }

        public void setOverallSimilarityPercentage(double overallSimilarityPercentage) {
            this.overallSimilarityPercentage = overallSimilarityPercentage;
        }
    }
}
