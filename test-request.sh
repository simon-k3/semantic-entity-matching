#!/bin/bash

# Test script for the Parts Embedding API
# This will start the Quarkus application and send a test request

echo "Testing Parts Embedding API..."
echo "-------------------------------"

# Test JSON content
TEST_JSON='{
  "parts": [
    {
      "partId": "MOCK-PART-001",
      "description": "Synthetic Sample Brake Pad Set, Front Axle Disc"
    },
    {
      "partId": "MOCK-PART-002",
      "description": "Synthetic Sample Engine Oil Filter Component"
    }
  ]
}'

echo "Sending test request to http://localhost:8080/api/embeddings"
echo ""

# Send the request
curl -X POST http://localhost:8080/api/embeddings \
  -H "Content-Type: text/plain" \
  -d "$TEST_JSON" \
  --silent | python3 -m json.tool | head -30

echo ""
echo "-------------------------------"
echo "Test completed! Check the response above."
