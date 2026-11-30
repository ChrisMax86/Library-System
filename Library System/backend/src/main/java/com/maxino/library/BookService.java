// BookService.java
package com.maxino.library;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Updates;
import org.bson.Document;
import org.bson.types.ObjectId;

import java.util.ArrayList;
import java.util.List;

public class BookService {

    private final MongoCollection<Document> collection;

    public BookService() {
        MongoDatabase db = MongoConfig.getDatabase();
        this.collection = db.getCollection("books");
    }

    public List<Document> getAll() {
        List<Document> result = new ArrayList<>();
        collection.find().into(result);
        return result;
    }

    public Document getById(String id) {
        return collection.find(
                Filters.eq(
                        "_id",
                        new ObjectId(id)
                )
        ).first();
    }

    public void create(
            Document book,
            Neo4jService neo4jService
    ) {

        // Existing behavior
        if (!book.containsKey("availableCopies")) {

            int total =
                    book.getInteger(
                            "totalCopies",
                            0
                    );

            book.append(
                    "availableCopies",
                    total
            );
        }

        collection.insertOne(book);

        // Neo4j implementation
        neo4jService.createBook(
                book.getObjectId("_id").toHexString(),
                book.getString("title"),
                book.getString("author"),
                book.getString("category"),
                book.getString("isbn")
        );
    }

    public void update(
            String id,
            Document updates,
            Neo4jService neo4jService
    ) {

        collection.updateOne(
                Filters.eq(
                        "_id",
                        new ObjectId(id)
                ),
                new Document(
                        "$set",
                        updates
                )
        );

        Document updatedBook =
                getById(id);

        if (updatedBook != null) {

            neo4jService.updateBook(
                    id,
                    updatedBook.getString("title"),
                    updatedBook.getString("author"),
                    updatedBook.getString("category"),
                    updatedBook.getString("isbn")
            );
        }
    }

    public boolean delete(
            String id,
            Neo4jService neo4jService
    ) {

        boolean deleted =
                collection.deleteOne(
                        Filters.eq(
                                "_id",
                                new ObjectId(id)
                        )
                ).getDeletedCount() > 0;

        if (deleted) {
            neo4jService.deleteBook(id);
        }

        return deleted;
    }

    public boolean decrementAvailable(
            String bookId
    ) {

        Document book =
                getById(bookId);

        if (book == null) {
            return false;
        }

        int available =
                book.getInteger(
                        "availableCopies",
                        0
                );

        if (available <= 0) {
            return false;
        }

        collection.updateOne(
                Filters.eq(
                        "_id",
                        book.getObjectId("_id")
                ),
                Updates.inc(
                        "availableCopies",
                        -1
                )
        );

        return true;
    }

    public void incrementAvailable(
            String bookId
    ) {

        Document book =
                getById(bookId);

        if (book == null) {
            return;
        }

        int total =
                book.getInteger(
                        "totalCopies",
                        0
                );

        int available =
                book.getInteger(
                        "availableCopies",
                        0
                );

        if (available < total) {

            collection.updateOne(
                    Filters.eq(
                            "_id",
                            book.getObjectId("_id")
                    ),
                    Updates.inc(
                            "availableCopies",
                            1
                    )
            );
        }
    }
}