package ru.urfu.wikisearch.api;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.Strictness;
import ru.urfu.wikisearch.model.Article;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class WikipediaResponseParser {
    private final Gson gson = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private final HtmlTextConverter htmlConverter = new HtmlTextConverter();

    public List<Article> parse(String json) throws SearchException {
        try {
            JsonObject root = gson.fromJson(json, JsonObject.class);
            if (root == null) {
                throw new MalformedResponseException();
            }
            if (root.has("error")) {
                throw new SearchException("Википедия отклонила запрос. Измените запрос или повторите позже.");
            }
            JsonObject query = readObject(root.get("query"));
            if (!query.has("search") || !query.get("search").isJsonArray()) {
                throw new MalformedResponseException();
            }
            JsonArray search = query.getAsJsonArray("search");
            List<Article> articles = new ArrayList<>();
            for (JsonElement element : search) {
                JsonObject item = readObject(element);
                long pageId = readPageId(item.get("pageid"));
                String title = readString(item, "title");
                if (title.isBlank()) {
                    throw new MalformedResponseException();
                }
                String snippet = item.has("snippet") ? readString(item, "snippet") : "";
                articles.add(new Article(pageId, title, htmlConverter.convert(snippet)));
            }
            return List.copyOf(articles);
        } catch (JsonParseException | MalformedResponseException | IOException exception) {
            throw new SearchException("Не удалось разобрать ответ Википедии. Повторите поиск позже.", exception);
        }
    }

    private JsonObject readObject(JsonElement value) {
        if (value == null || !value.isJsonObject()) {
            throw new MalformedResponseException();
        }
        return value.getAsJsonObject();
    }

    private long readPageId(JsonElement id) {
        if (id == null || !id.isJsonPrimitive() || !id.getAsJsonPrimitive().isNumber()) {
            throw new MalformedResponseException();
        }
        long pageId;
        try {
            pageId = id.getAsBigDecimal().longValueExact();
        } catch (ArithmeticException | NumberFormatException exception) {
            throw new MalformedResponseException(exception);
        }
        if (pageId <= 0) {
            throw new MalformedResponseException();
        }
        return pageId;
    }

    private String readString(JsonObject object, String name) {
        JsonElement value = object.get(name);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw new MalformedResponseException();
        }
        return value.getAsString();
    }

    private static final class MalformedResponseException extends RuntimeException {
        private MalformedResponseException() {
        }

        private MalformedResponseException(Throwable cause) {
            super(cause);
        }
    }
}
