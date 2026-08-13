package com.vehicle.parts;

public class PartSearchResult {
    private String partId;
    private String description;
    private String text;
    private double score;

    public PartSearchResult() {
    }

    public PartSearchResult(String partId, String description, String text, double score) {
        this.partId = partId;
        this.description = description;
        this.text = text;
        this.score = score;
    }

    public String getPartId() {
        return partId;
    }

    public void setPartId(String partId) {
        this.partId = partId;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public double getScore() {
        return score;
    }

    public void setScore(double score) {
        this.score = score;
    }
}
