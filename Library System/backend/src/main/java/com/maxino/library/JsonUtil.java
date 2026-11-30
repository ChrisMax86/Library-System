// JsonUtil.java
package com.maxino.library;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.bson.Document;
import org.bson.types.ObjectId;

import java.util.List;
import java.util.stream.Collectors;

public class JsonUtil {

    private static final Gson gson = new GsonBuilder().setDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").create();

    public static String toJson(Document doc) {
        if (doc == null) return "{}";
        return gson.toJson(convertIds(doc));
    }

    public static String toJson(List<Document> docs) {
        List<Object> list = docs.stream()
                .map(JsonUtil::convertIds)
                .collect(Collectors.toList());
        return gson.toJson(list);
    }

    public static Document fromJson(String json) {
        return Document.parse(json);
    }

    private static Document convertIds(Document doc) {
        Document copy = new Document(doc);
        ObjectId id = copy.getObjectId("_id");
        if (id != null) {
            copy.put("_id", id.toHexString());
        }
        ObjectId userId = copy.getObjectId("userId");
        if (userId != null) {
            copy.put("userId", userId.toHexString());
        }
        ObjectId bookId = copy.getObjectId("bookId");
        if (bookId != null) {
            copy.put("bookId", bookId.toHexString());
        }
        return copy;
    }
}