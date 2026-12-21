package com.example.restaurant.infrastructure.ai;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.AbstractEmbeddingModel;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

/**
 * Deterministic multilingual (EN / PT-BR) feature-hashing EmbeddingModel fallback when no external
 * GEMINI_API_KEY is configured, enabling real cosine-similarity vector search offline and in tests.
 */
public class DeterministicMultilingualEmbeddingModel extends AbstractEmbeddingModel {

    private static final Map<String, String> BILINGUAL_CONCEPTS =
            Map.ofEntries(
                    Map.entry("seafood", "marisco peixe camarao seafood"),
                    Map.entry("camarao", "marisco peixe camarao seafood"),
                    Map.entry("peixe", "marisco peixe camarao seafood"),
                    Map.entry("steak", "churrasco carne picanha steakhouse"),
                    Map.entry("steakhouse", "churrasco carne picanha steakhouse"),
                    Map.entry("churrasco", "churrasco carne picanha steakhouse"),
                    Map.entry("churrascaria", "churrasco carne picanha steakhouse"),
                    Map.entry("picanha", "churrasco carne picanha steakhouse"),
                    Map.entry("italian", "italiano massa pizza pasta"),
                    Map.entry("italiano", "italiano massa pizza pasta"),
                    Map.entry("italiana", "italiano massa pizza pasta"),
                    Map.entry("pasta", "italiano massa pizza pasta"),
                    Map.entry("massa", "italiano massa pizza pasta"),
                    Map.entry("pizza", "italiano massa pizza pasta"),
                    Map.entry("japanese", "japones sushi sashimi ramen"),
                    Map.entry("japones", "japones sushi sashimi ramen"),
                    Map.entry("japonesa", "japones sushi sashimi ramen"),
                    Map.entry("sushi", "japones sushi sashimi ramen"),
                    Map.entry("brazilian", "brasileiro nordestino feijoada"),
                    Map.entry("brasileira", "brasileiro nordestino feijoada"),
                    Map.entry("nordestina", "brasileiro nordestino feijoada"),
                    Map.entry("vegan", "vegano vegetariano natural"),
                    Map.entry("vegano", "vegano vegetariano natural"));

    private final int vectorDimensions;

    public DeterministicMultilingualEmbeddingModel(int vectorDimensions) {
        this.vectorDimensions = Math.max(vectorDimensions, 64);
        this.embeddingDimensions.set(this.vectorDimensions);
    }

    @Override
    public float[] embed(Document document) {
        String text = document == null ? "" : document.getText();
        return computeVector(text);
    }

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        List<String> instructions = request.getInstructions();
        List<Embedding> embeddings = new ArrayList<>(instructions.size());
        for (int i = 0; i < instructions.size(); i++) {
            embeddings.add(new Embedding(computeVector(instructions.get(i)), i));
        }
        return new EmbeddingResponse(embeddings);
    }

    @Override
    public int dimensions() {
        return vectorDimensions;
    }

    private float[] computeVector(String rawText) {
        float[] vector = new float[vectorDimensions];
        if (rawText == null || rawText.isBlank()) {
            vector[0] = 1.0f;
            return vector;
        }
        String normalized =
                Normalizer.normalize(rawText.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                        .replaceAll("\\p{M}+", "");
        StringBuilder expanded = new StringBuilder(normalized);
        for (String token : normalized.split("[^a-z0-9]+")) {
            String synonym = BILINGUAL_CONCEPTS.get(token);
            if (synonym != null) {
                expanded.append(' ').append(synonym);
            }
        }
        String[] allTokens = expanded.toString().split("[^a-z0-9]+");
        for (String token : allTokens) {
            if (token.length() >= 2) {
                int hash = token.hashCode();
                int bucket = Math.floorMod(hash, vectorDimensions);
                float sign = ((hash >>> 31) == 0) ? 1.0f : -1.0f;
                vector[bucket] += sign;
            }
        }
        normalizeL2(vector);
        return vector;
    }

    private static void normalizeL2(float[] vector) {
        double sumSq = 0.0;
        for (float v : vector) {
            sumSq += (double) v * v;
        }
        if (sumSq <= 1e-12) {
            vector[0] = 1.0f;
            return;
        }
        float invNorm = (float) (1.0 / Math.sqrt(sumSq));
        for (int i = 0; i < vector.length; i++) {
            vector[i] *= invNorm;
        }
    }
}
