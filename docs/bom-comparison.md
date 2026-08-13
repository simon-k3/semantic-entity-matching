# Bill of Materials (BOM) Semantic Comparison Guide

This guide details the BOM comparison and part substitution analysis engine powered by semantic vector embeddings.

---

## Overview

The BOM comparison feature evaluates two Bills of Materials (`bomA` and `bomB`) to determine:

1. **Exact Matches**: Parts sharing identical `partId` values.
2. **Similar Parts (Potential Substitutions)**: Parts with different `partId`s but semantically equivalent descriptions (e.g. *"Brake pad set, front axle ceramic"* vs *"Ceramic brake pads for front disc"*).
3. **Unique Parts**: Parts present exclusively in `bomA` or `bomB`.
4. **Overall Similarity Metric**: Weighted percentage score representing structural and functional equivalence between the BOMs.

---

## Interactive Evaluation Dashboard UI

In addition to the REST API, the application features an interactive web interface accessible at **`http://localhost:8080/index.html`**.

### Dashboard Workflows

The web dashboard supports two primary modes of operation:

1. **Upload Two Custom BOM Files (`bomA` and `bomB`)**:
   - Upload any custom `bomA.json` and `bomB.json` files via the browser UI.
   - Automatically builds candidate pairs, generates embeddings in parallel, computes cosine similarity, stratifies pairs into difficulty buckets (0.95–1.00, 0.80–0.95, 0.50–0.80, 0.00–0.50), and triggers LLM pair evaluations.

2. **Upload a Golden Benchmark Dataset (CSV)**:
   - Upload a pre-labeled Golden CSV containing columns: `Part_A`, `Part_B`, `Ground_Truth` (`MATCH`/`NO_MATCH`), `Difficulty_Bucket`, and `EM_Issue_Simulated`.
   - Overrides default pair generation to benchmark model and embedding predictions directly against ground truth labels.
   - Computes evaluation metrics: **Accuracy, Precision, Recall, Specificity, and F1-Score**.

3. **Built-in Sample Evaluation**:
   - Submitting without attaching files automatically stages the default sample files (`bom-a.json` and `bom-b.json`).

4. **Export Capabilities**:
   - **Download Raw Predictions (CSV)**: Exports `raw_predictions.csv` with pair-by-pair predictions, scores, and outcomes (TP/FP/FN/TN).
   - **Download Summary Metrics (CSV)**: Exports `summary_metrics.csv` with per-bucket and pooled evaluation metrics.

### Bundled Golden Dataset & Experiment Results

The repository includes ready-to-use evaluation datasets in `src/main/resources/boms/`:

- **`bom_entity_matching_golden_dataset.csv`**: Full benchmark dataset with pre-labeled ground truth pairs across difficulty buckets. Upload this file directly in Step 1 of the dashboard to run evaluation benchmarks.
- **`raw_predictions-2.csv`**: Sample experiment output file containing model predictions, cosine vector scores, outcome classifications, and step-by-step LLM reasoning chains.

---

## How It Works

```
┌──────────┐      Embed & Store in Vector DB       ┌────────────────────────┐
│  BOM A   ├──────────────────────────────────────►│ Temporary Vector Store │
└──────────┘                                       └───────────┬────────────┘
                                                               │
                                                               │ Cosine Similarity Search
┌──────────┐                                                   ▼
│  BOM B   ├───────────────────────────────────────────────────┴─────────────────────►
└──────────┘  Match Exact Part IDs -> Search Top Similar Descriptions (Threshold >= 75%)
```

1. **In-Memory / Vector Storage**: `bomA` parts are processed and converted into vector embeddings.
2. **Exact Matching**: Checks if each `partId` in `bomB` exists in `bomA`.
3. **Semantic Similarity Search**: Unmatched parts in `bomB` are searched against `bomA` using cosine distance. Matches meeting or exceeding the similarity threshold (**75%**) are classified as potential substitutions.
4. **Unmatched Classification**: Unmatched parts are classified as unique to their respective BOMs.
5. **Score Aggregation**: Calculates summary statistics and overall similarity percentage.

---

## REST API Reference

### Compare Two BOMs

- **Endpoint:** `POST /api/bom/compare`
- **Content-Type:** `application/json`

#### Request Body Structure:

```json
{
  "bomA": "{\"parts\": [{\"partId\": \"P001\", \"description\": \"Front Brake Rotor 300mm\"}]}",
  "bomB": "{\"parts\": [{\"partId\": \"P002\", \"description\": \"Brake disc, front axle 300mm\"}]}"
}
```

> **Note:** The values of `bomA` and `bomB` are JSON strings containing the parts list.

---

## Usage Examples

### Option 1: Run Test Script (Recommended)

```bash
./test-bom-comparison.sh
```

### Option 2: Using `curl` with `jq`

```bash
curl -X POST http://localhost:8080/api/bom/compare \
  -H "Content-Type: application/json" \
  -d "{
    \"bomA\": $(cat bom-a.json | jq -c . | jq -Rs .),
    \"bomB\": $(cat bom-b.json | jq -c . | jq -Rs .)
  }" | jq .
```

---

## Response Specification

```json
{
  "exactMatches": [
    {
      "partInBomA": {
        "partId": "MOCK-PART-001",
        "description": "Synthetic Sample Electronic Control Unit"
      },
      "partInBomB": {
        "partId": "MOCK-PART-001",
        "description": "Synthetic Sample Electronic Control Unit"
      },
      "similarityScore": 1.0,
      "matchType": "EXACT"
    }
  ],
  "similarParts": [
    {
      "partInBomA": {
        "partId": "MOCK-PART-002",
        "description": "Synthetic Sample Brake pad set front axle ceramic"
      },
      "partInBomB": {
        "partId": "MOCK-PART-003",
        "description": "Synthetic Sample Ceramic brake pads for front disc"
      },
      "similarityScore": 0.89,
      "matchType": "SIMILAR"
    }
  ],
  "uniqueInBomA": [
    {
      "partId": "MOCK-PART-004",
      "description": "Synthetic Sample Engine oil filter high performance"
    }
  ],
  "uniqueInBomB": [
    {
      "partId": "MOCK-PART-005",
      "description": "Synthetic Sample Battery 12V 80Ah AGM"
    }
  ],
  "summary": {
    "totalPartsInBomA": 3,
    "totalPartsInBomB": 3,
    "exactMatchCount": 1,
    "similarMatchCount": 1,
    "uniqueInBomACount": 1,
    "uniqueInBomBCount": 1,
    "overallSimilarityPercentage": 56.7
  }
}
```

---

## Metric Breakdown & Formulas

### Match Classifications

| Classification | Similarity Score | Meaning | Action |
|---|---|---|---|
| **Exact Match** | `1.0` (100%) | Identical Part ID in both BOMs | Shared part across BOMs |
| **Similar Part** | `0.75` to `0.99` | Different Part IDs, semantically similar descriptions | Potential equivalent or substitution |
| **Unique Part** | `< 0.75` | No matching part in target BOM | Added or removed part |

### Overall Similarity Formula

$$\text{Overall Similarity (\%)} = \frac{(\text{Exact Matches} \times 1.0) + (\text{Similar Matches} \times 0.7)}{\max(\text{Size}_{\text{BOM A}}, \text{Size}_{\text{BOM B}})} \times 100$$

#### Score Ranges:
- **90% – 100%**: Virtually identical BOMs.
- **70% – 89%**: High similarity with minor substitutions/revisions.
- **50% – 69%**: Moderate similarity (product variants or partial redesign).
- **< 50%**: Low similarity (different product lines or major redesign).

---

## Primary Use Cases

1. **Engineering Revisions**: Track changes between BOM v1.0 and BOM v2.0.
2. **Second-Source Supplier Identification**: Find substitute components from alternative vendors.
3. **Product Variant Analysis**: Identify common platform components vs variant-specific parts.
4. **Parts Standardization**: Eliminate duplicate part numbers describing the same component.

---

## Clear BOM Comparison Session

Clear temporary vectors generated during comparison sessions:

- **Endpoint:** `DELETE /api/bom/clear`

```bash
curl -X DELETE http://localhost:8080/api/bom/clear
```
