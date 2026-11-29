package ch.y.bitite.safespot.network;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Turns an error body of SafeSpotAPI (RFC 7807 "problem details") into a short readable message,
 * e.g. {"title":"...","errors":{"Latitude":["..."]}} gives the validation messages.
 */
public final class ApiErrorParser {

    private ApiErrorParser() {
    }

    /**
     * @param body Raw error body (may be null or not JSON).
     * @return The messages found, or null when nothing useful is in the body.
     */
    public static String parse(String body) {
        if (body == null || body.trim().isEmpty()) {
            return null;
        }
        try {
            JsonElement root = JsonParser.parseString(body);
            if (!root.isJsonObject()) {
                return null;
            }
            JsonObject problem = root.getAsJsonObject();
            if (problem.has("errors") && problem.get("errors").isJsonObject()) {
                List<String> messages = new ArrayList<>();
                for (Map.Entry<String, JsonElement> field : problem.getAsJsonObject("errors").entrySet()) {
                    if (field.getValue().isJsonArray()) {
                        for (JsonElement message : field.getValue().getAsJsonArray()) {
                            messages.add(message.getAsString());
                        }
                    }
                }
                if (!messages.isEmpty()) {
                    return String.join(" ", messages);
                }
            }
            if (problem.has("detail") && problem.get("detail").isJsonPrimitive()) {
                return problem.get("detail").getAsString();
            }
            if (problem.has("title") && problem.get("title").isJsonPrimitive()) {
                return problem.get("title").getAsString();
            }
            return null;
        } catch (RuntimeException e) {
            // Not JSON (HTML error page of a proxy, empty body...).
            return null;
        }
    }
}
