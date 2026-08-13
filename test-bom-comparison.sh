#!/bin/bash

# BOM Comparison Test Script
# Compares two Bills of Materials using semantic search

BASE_URL="http://localhost:8080"
BOM_API="$BASE_URL/api/bom"

echo "=== BOM Comparison Test ==="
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

# Read BOMs
BOM_A=$(cat bom-a.json)
BOM_B=$(cat bom-b.json)

echo "2. Comparing BOMs..."
echo "   BOM A: bom-a.json (5 parts)"
echo "   BOM B: bom-b.json (6 parts)"
echo

# Create comparison request
COMPARISON_REQUEST=$(cat <<EOF
{
  "bomA": $(cat bom-a.json | jq -c .),
  "bomB": $(cat bom-b.json | jq -c .)
}
EOF
)

# Compare BOMs
RESULT=$(curl -s -X POST "$BOM_API/compare" \
  -H "Content-Type: application/json" \
  -d "$COMPARISON_REQUEST")

echo "3. Comparison Results:"
echo
echo "$RESULT" | python3 -c "
import sys
import json

try:
    data = json.load(sys.stdin)
    
    print('📊 SUMMARY')
    print('=' * 60)
    summary = data.get('summary', {})
    print(f\"  Total parts in BOM A: {summary.get('totalPartsInBomA', 0)}\")
    print(f\"  Total parts in BOM B: {summary.get('totalPartsInBomB', 0)}\")
    print(f\"  Exact matches: {summary.get('exactMatchCount', 0)}\")
    print(f\"  Similar parts: {summary.get('similarMatchCount', 0)}\")
    print(f\"  Unique to BOM A: {summary.get('uniqueInBomACount', 0)}\")
    print(f\"  Unique to BOM B: {summary.get('uniqueInBomBCount', 0)}\")
    print(f\"  Overall similarity: {summary.get('overallSimilarityPercentage', 0):.1f}%\")
    print()
    
    exact = data.get('exactMatches', [])
    if exact:
        print('✅ EXACT MATCHES')
        print('=' * 60)
        for match in exact:
            partA = match['partInBomA']
            partB = match['partInBomB']
            print(f\"  Part ID: {partA['partId']}\")
            print(f\"    BOM A: {partA['description']}\")
            print(f\"    BOM B: {partB['description']}\")
            print()
    
    similar = data.get('similarParts', [])
    if similar:
        print('🔄 SIMILAR PARTS (Potential Substitutions)')
        print('=' * 60)
        for match in similar:
            partA = match['partInBomA']
            partB = match['partInBomB']
            score = match['similarityScore']
            print(f\"  Similarity: {score:.2%}\")
            print(f\"    BOM A: {partA['partId']} - {partA['description']}\")
            print(f\"    BOM B: {partB['partId']} - {partB['description']}\")
            print()
    
    uniqueA = data.get('uniqueInBomA', [])
    if uniqueA:
        print('🔵 UNIQUE TO BOM A (Not in BOM B)')
        print('=' * 60)
        for part in uniqueA:
            print(f\"  {part['partId']}: {part['description']}\")
        print()
    
    uniqueB = data.get('uniqueInBomB', [])
    if uniqueB:
        print('🟢 UNIQUE TO BOM B (Not in BOM A)')
        print('=' * 60)
        for part in uniqueB:
            print(f\"  {part['partId']}: {part['description']}\")
        print()
    
except Exception as e:
    print(f'Error parsing JSON: {e}')
    print('Raw response:')
    print(sys.stdin.read())
" 2>/dev/null || echo "$RESULT" | jq .

echo
echo "4. Cleaning up comparison data..."
curl -s -X DELETE "$BOM_API/clear" > /dev/null
echo "✅ Cleanup complete"
echo
echo "=== Test Complete ==="
