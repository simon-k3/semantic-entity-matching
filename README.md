# Vehicle Parts Embedding & BOM Comparison Application

A high-performance Quarkus application for generating semantic vector embeddings of vehicle parts, managing persistent vector storage in PostgreSQL (`pgvector`), performing semantic similarity searches, and comparing Bills of Materials (BOMs) for part substitutions.

Powered by **LangChain4j** and the local **`all-MiniLM-L6-v2`** ONNX embedding model (384 dimensions, zero external API dependencies).

---

## Key Features

- ⚡ **In-Memory Embedding Generation**: Instant 384-dimensional vector embedding generation for vehicle part descriptions.
- 🐘 **PostgreSQL `pgvector` Storage**: Persistent vector database storage with cosine distance indexing (`IVFFlat` & `HNSW`).
- 🔍 **Semantic Search**: Search part catalogs using natural language queries (e.g. *"front brake disc"*, *"engine oil filter"*).
- 📊 **BOM Semantic Comparison**: Compare two Bills of Materials to discover exact matches, semantically equivalent part substitutions, and unique components.
- 🎯 **Evaluation Dashboard**: Interactive visual web interface to run evaluations, benchmark similarity scores, and inspect BOM match performance.
- 🚀 **Local & Private Execution**: Embeddings are computed locally on host CPU—no external API keys or cloud dependencies needed.

---

## Tech Stack & Prerequisites

- **Java**: 21+
- **Framework**: Quarkus 3.30.3
- **Embedding Model**: LangChain4j 0.36.2 (`all-MiniLM-L6-v2`, 384 dimensions)
- **Database**: PostgreSQL 12+ with `pgvector` extension
- **Build Tool**: Maven 3.8+

---

## Quick Start

### 1. Start PostgreSQL with pgvector

Launch PostgreSQL with `pgvector` pre-installed using Docker Compose:

```bash
docker-compose up -d
```

### 2. Run Application in Development Mode

```bash
./mvnw quarkus:dev
```

The application will start on `http://localhost:8080`.

> 💡 **Quarkus Dev UI**: Available at [http://localhost:8080/q/dev/](http://localhost:8080/q/dev/) during dev mode.
> 💡 **Evaluation Dashboard**: Available at [http://localhost:8080/index.html](http://localhost:8080/index.html).

### 3. Run Verification Tests

Run the automated test scripts:

```bash
# Test in-memory embedding generation
./test-request.sh

# Test PostgreSQL vector store & semantic search
./test-vector-store.sh

# Test BOM semantic comparison
./test-bom-comparison.sh
```

---

## Evaluation Dashboard UI

The application includes an interactive web dashboard accessible at **`http://localhost:8080/index.html`**.

### Dashboard Features

1. **Upload Custom BOM Files (`bomA` & `bomB`)**:
   - Select and upload two custom BOM JSON files.
   - Automatically parses vehicle parts, builds candidate pairs, generates vector embeddings in parallel, and stratifies pairs across similarity score difficulty buckets (0.95–1.00, 0.80–0.95, 0.50–0.80, 0.00–0.50).
2. **Upload a Golden Dataset (CSV)**:
   - Upload a pre-labeled benchmark CSV (`Part_A`, `Part_B`, `Ground_Truth`, `Difficulty_Bucket`, `EM_Issue_Simulated`).
   - Automatically benchmarks predictions against ground truth labels to compute **Accuracy, Precision, Recall, Specificity, and F1-Score**.
3. **Default Sample Execution**:
   - Submitting without selecting files automatically uses the default sample BOMs (`bom-a.json` & `bom-b.json`).
4. **CSV Export**:
   - Download raw model predictions (`raw_predictions.csv`) or aggregated metrics summaries (`summary_metrics.csv`).

### Included Benchmark Resources & Experiment Data

The repository includes pre-packaged datasets in `src/main/resources/boms/`:

- 📄 **`bom_entity_matching_golden_dataset.csv`**: Golden benchmark dataset containing part pairs stratified by difficulty buckets with ground truth labels (`MATCH`/`NO_MATCH`) and simulated data issues (e.g. capitalization variance, missing spaces, formatting artifacts).
- 📊 **`raw_predictions-2.csv`**: Completed experiment evaluation results containing pair-by-pair vector similarity scores, model predictions, outcomes (`TP`/`FP`/`FN`/`TN`), and detailed step-by-step LLM reasoning.

---

## API Reference


### 1. In-Memory Embeddings (`/api/embeddings`)

Generate embeddings without persisting to database.

```bash
curl -X POST http://localhost:8080/api/embeddings \
  -H "Content-Type: text/plain" \
  -d '{
  "parts": [
    {
      "partId": "MOCK-PART-001",
      "description": "Synthetic Sample Brake Pad Set, Front Axle Disc"
    }
  ]
}'
```

---

### 2. PGVector Storage & Semantic Search (`/api/vector-store`)

#### Store Embeddings in PostgreSQL
```bash
curl -X POST http://localhost:8080/api/vector-store/store \
  -H "Content-Type: text/plain" \
  -d @src/main/resources/boms/sample-parts.json
```

#### Search Similar Parts
```bash
curl "http://localhost:8080/api/vector-store/search?query=engine%20control&limit=5"
```

#### Delete Embeddings by Part ID
```bash
curl -X DELETE http://localhost:8080/api/vector-store/part/MOCK-PART-001
```

#### Clear All Embeddings
```bash
curl -X DELETE http://localhost:8080/api/vector-store/clear
```

---

### 3. BOM Semantic Comparison (`/api/bom`)

Compare two BOMs to detect exact matches, potential part substitutions, and unique parts.

```bash
curl -X POST http://localhost:8080/api/bom/compare \
  -H "Content-Type: application/json" \
  -d '{
    "bomA": "{\"parts\": [{\"partId\": \"P1\", \"description\": \"Front brake pad ceramic\"}]}",
    "bomB": "{\"parts\": [{\"partId\": \"P2\", \"description\": \"Ceramic front axle brake pad\"}]}"
  }'
```

---

### 4. Evaluation Dashboard API (`/api/dashboard`)

Endpoints powering the web dashboard (`/index.html`):

- **Stage Files & Build Pairs**: `POST /api/dashboard/stage` (`multipart/form-data` with `bomA`, `bomB`, or `goldenCsv`)
- **Trigger LLM Evaluation**: `POST /api/dashboard/trigger/{jobId}`
- **Check Job Status**: `GET /api/dashboard/status/{jobId}`
- **View Staged/Results HTML**: `GET /api/dashboard/staged/{jobId}` and `GET /api/dashboard/results/{jobId}`
- **Export CSV Predictions/Metrics**: `GET /api/dashboard/export/raw/{jobId}` and `GET /api/dashboard/export/summary/{jobId}`


---

## Deep-Dive Documentation

For detailed technical guides and configuration specifications, check the [`docs/`](docs/) directory:

- 📘 **[PostgreSQL PGVector Integration Guide](docs/pgvector.md)**: Database schema, IVFFlat vs HNSW vector indexing, connection pooling, and performance tuning.
- 📗 **[BOM Semantic Comparison Guide](docs/bom-comparison.md)**: Semantic matching algorithm, substitution detection threshold, scoring formulas, and CI/CD integration.

---

## Packaging & Production Build

### Standard JVM Application
```bash
./mvnw clean package
java -jar target/quarkus-app/quarkus-run.jar
```

### Single Über-JAR
```bash
./mvnw clean package -Dquarkus.package.jar.type=uber-jar
java -jar target/*-runner.jar
```

### Native Executable (GraalVM / Container)
```bash
# Build native binary in container
./mvnw package -Dnative -Dquarkus.native.container-build=true

# Run native executable
./target/parts-embedding-1.0.0-SNAPSHOT-runner
```

---

## License

This project is open source and available under the standard repository license.
