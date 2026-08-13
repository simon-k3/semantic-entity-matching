package com.vehicle.parts;

import java.util.List;

public class PartEmbedding {
    private String partId;
    private String text;
    private List<Float> embedding;

    public PartEmbedding() {
    }

    public PartEmbedding(String partId, String text, List<Float> embedding) {
        this.partId = partId;
        this.text = text;
        this.embedding = embedding;
    }

    public String getPartId() {
        return partId;
    }

    public void setPartId(String partId) {
        this.partId = partId;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public List<Float> getEmbedding() {
        return embedding;
    }

    public void setEmbedding(List<Float> embedding) {
        this.embedding = embedding;
    }
}
