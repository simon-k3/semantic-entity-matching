#!/bin/bash

echo "Running BOM comparison..."
echo ""

# Run comparison - HTML will be auto-generated on server
curl -X POST http://localhost:8080/api/bom/compare \
  -F "bomA=@src/main/resources/boms/bom-a.json;type=application/json" \
  -F "bomB=@src/main/resources/boms/bom-b.json;type=application/json" \
  -F "generateHtml=true" \
  > comparison-result.json 2>&1

echo ""
echo "Results:"
echo "- JSON saved to: comparison-result.json"
echo "- HTML report auto-generated on server: comparison-result.html"
echo ""
echo "To disable HTML generation, add: -F 'generateHtml=false'"

