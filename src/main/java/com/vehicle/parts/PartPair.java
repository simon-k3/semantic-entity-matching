package com.vehicle.parts;

public class PartPair {
    private VehiclePart partInBomA;
    private VehiclePart partInBomB;
    private Boolean isMatch; // Can be null if not evaluated
    private String evaluationReason;
    private Double similarityScore;
    
    // Golden Dataset fields
    private String groundTruth;
    private String goldenDifficultyBucket;
    private String simulatedIssue;

    public PartPair() {
    }

    public PartPair(VehiclePart partInBomA, VehiclePart partInBomB) {
        this.partInBomA = partInBomA;
        this.partInBomB = partInBomB;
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

    public Boolean getIsMatch() {
        return isMatch;
    }

    public void setIsMatch(Boolean match) {
        isMatch = match;
    }

    public String getEvaluationReason() {
        return evaluationReason;
    }

    public void setEvaluationReason(String evaluationReason) {
        this.evaluationReason = evaluationReason;
    }

    public Double getSimilarityScore() {
        return similarityScore;
    }

    public void setSimilarityScore(Double similarityScore) {
        this.similarityScore = similarityScore;
    }

    public String getGroundTruth() {
        return groundTruth;
    }

    public void setGroundTruth(String groundTruth) {
        this.groundTruth = groundTruth;
    }

    public String getGoldenDifficultyBucket() {
        return goldenDifficultyBucket;
    }

    public void setGoldenDifficultyBucket(String goldenDifficultyBucket) {
        this.goldenDifficultyBucket = goldenDifficultyBucket;
    }

    public String getSimulatedIssue() {
        return simulatedIssue;
    }

    public void setSimulatedIssue(String simulatedIssue) {
        this.simulatedIssue = simulatedIssue;
    }
}
