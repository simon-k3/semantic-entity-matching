package com.vehicle.parts;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public class VehiclePart {
    private String partId;
    private String description;
    private String sfc;
    private String path;

    public VehiclePart() {
    }

    public VehiclePart(String partId, String description) {
        this.partId = partId;
        this.description = description;
    }

    public VehiclePart(String partId, String description, String sfc) {
        this.partId = partId;
        this.description = description;
        this.sfc = sfc;
    }

    public VehiclePart(String partId, String description, String sfc, String path) {
        this.partId = partId;
        this.description = description;
        this.sfc = sfc;
        this.path = path;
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

    public String getSfc() {
        return sfc;
    }

    public void setSfc(String sfc) {
        this.sfc = sfc;
    }

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }

    public String toEmbeddingText() {
        StringBuilder sb = new StringBuilder();
        if (path != null && !path.isEmpty()) {
            sb.append(String.format("Path: %s. ", path));
        }
        sb.append(String.format("Part ID: %s. Description: %s.", partId, description));
        if (sfc != null && !sfc.isEmpty()) {
            sb.append(String.format(" SFC: %s.", sfc));
        }
        return sb.toString();
    }
}
