package ch.y.bitite.safespot.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class ApiErrorParserTest {

    @Test
    public void validationErrorsAreJoined() {
        String body = "{\"title\":\"One or more validation errors occurred.\",\"status\":400,"
                + "\"errors\":{\"Latitude\":[\"Latitude is invalid.\"],\"Description\":[\"A description or a voice memo is required.\"]}}";
        assertEquals("Latitude is invalid. A description or a voice memo is required.", ApiErrorParser.parse(body));
    }

    @Test
    public void detailThenTitleAreUsedWithoutErrors() {
        assertEquals("Please try again later.", ApiErrorParser.parse("{\"title\":\"Too many requests\",\"detail\":\"Please try again later.\"}"));
        assertEquals("Not Found", ApiErrorParser.parse("{\"title\":\"Not Found\",\"status\":404}"));
    }

    @Test
    public void nonJsonOrEmptyBodiesGiveNull() {
        assertNull(ApiErrorParser.parse(null));
        assertNull(ApiErrorParser.parse(""));
        assertNull(ApiErrorParser.parse("<html>502 Bad Gateway</html>"));
        assertNull(ApiErrorParser.parse("[1,2]"));
        assertNull(ApiErrorParser.parse("{}"));
    }
}
