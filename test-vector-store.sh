#!/bin/bash

# Test script for pgvector vector store endpoints
# Requires PostgreSQL with pgvector running and application started

BASE_URL="http://localhost:8080"
VECTOR_STORE_URL="$BASE_URL/api/vector-store"

echo "=== Vehicle Parts Vector Store Test ==="
echo

# Check if application is running
echo "1. Checking if application is running..."
if ! curl -s -f "$BASE_URL/q/health" > /dev/null 2>&1; then
    echo "❌ Application is not running at $BASE_URL"
    echo "Please start the application with: ./mvnw quarkus:dev"
    exit 1
fi
echo "✅ Application is running"
echo

# Store embeddings
echo "2. Storing vehicle part embeddings..."
STORE_RESPONSE=$(curl -s -X POST "$VECTOR_STORE_URL/store" \
  -H "Content-Type: text/plain" \
  -d '{
  "parts": [
    {
      "partId": "MOCK-PART-001",
      "description": "Synthetic Sample Brake Pad Set, Front Axle Disc"
    },
    {
      "partId": "MOCK-PART-002",
      "description": "Synthetic Sample Engine Oil Filter Component"
    },
    {
      "partId": "MOCK-PART-003",
      "description": "Synthetic Sample Electronic Control Module Assembly"
    },
    {
      "partId": "MOCK-PART-004",
      "description": "Synthetic Sample Rear Suspension Coil Spring"
    }
  ]
}')

echo "$STORE_RESPONSE" | python3 -m json.tool 2>/dev/null || echo "$STORE_RESPONSE"
echo

# Search for similar parts
echo "3. Searching for parts related to 'engine control'..."
SEARCH_RESPONSE=$(curl -s "$VECTOR_STORE_URL/search?query=engine%20control&limit=3")
echo "$SEARCH_RESPONSE" | python3 -m json.tool 2>/dev/null || echo "$SEARCH_RESPONSE"
echo

echo "4. Searching for parts related to 'brake system'..."
SEARCH_RESPONSE=$(curl -s "$VECTOR_STORE_URL/search?query=brake%20system&limit=3")
echo "$SEARCH_RESPONSE" | python3 -m json.tool 2>/dev/null || echo "$SEARCH_RESPONSE"
echo

echo "5. Searching for parts related to 'oil filter'..."
SEARCH_RESPONSE=$(curl -s "$VECTOR_STORE_URL/search?query=oil%20filter&limit=3")
echo "$SEARCH_RESPONSE" | python3 -m json.tool 2>/dev/null || echo "$SEARCH_RESPONSE"
echo

# Delete a specific part
echo "6. Deleting part MOCK-PART-001..."
DELETE_RESPONSE=$(curl -s -X DELETE "$VECTOR_STORE_URL/part/MOCK-PART-001")
echo "$DELETE_RESPONSE" | python3 -m json.tool 2>/dev/null || echo "$DELETE_RESPONSE"
echo

# Verify deletion by searching again
echo "7. Verifying deletion (searching for 'brake')..."
SEARCH_RESPONSE=$(curl -s "$VECTOR_STORE_URL/search?query=brake&limit=5")
echo "$SEARCH_RESPONSE" | python3 -m json.tool 2>/dev/null || echo "$SEARCH_RESPONSE"
echo

echo "=== Test Complete ==="
echo
echo "To clean up (delete all embeddings), run:"
echo "  curl -X DELETE $VECTOR_STORE_URL/clear"
