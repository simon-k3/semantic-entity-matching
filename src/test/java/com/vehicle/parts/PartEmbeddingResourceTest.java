package com.vehicle.parts;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.notNullValue;

@QuarkusTest
class PartEmbeddingResourceTest {
    @Test
    void testGenerateEmbeddingsEndpoint() {
        String testJson = "{\n" +
                "  \"parts\": [\n" +
                "    {\n" +
                "      \"partId\": \"MOCK-PART-001\",\n" +
                "      \"description\": \"Synthetic Sample Brake Pad Set\"\n" +
                "    }\n" +
                "  ]\n" +
                "}";

        given()
          .contentType("text/plain")
          .body(testJson)
          .when().post("/api/embeddings")
          .then()
             .statusCode(200)
             .body(notNullValue());
    }
}