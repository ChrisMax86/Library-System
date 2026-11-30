// BorrowingService.java
package com.maxino.library;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Updates;
import org.bson.Document;
import org.bson.types.ObjectId;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class BorrowingService {

    private static final int MAX_BOOKS_PER_USER = 5;

    private final MongoCollection<Document> collection;
    private final MongoCollection<Document> accountCollection;
    private final MongoCollection<Document> bookCollection;
    private final BookService bookService;
    private final Neo4jService neo4jService;

    public BorrowingService(
            BookService bookService,
            Neo4jService neo4jService
    ) {

        MongoDatabase db =
                MongoConfig.getDatabase();

        this.collection =
                db.getCollection("borrowings");

        this.accountCollection =
                db.getCollection("accounts");

        this.bookCollection =
                db.getCollection("books");

        this.bookService =
                bookService;

        this.neo4jService =
                neo4jService;
    }

    public List<Document> getAll() {

        List<Document> list =
                new ArrayList<>();

        collection.find().into(list);

        return list;
    }

    public List<Document> getActiveBorrowings() {

        List<Document> list =
                new ArrayList<>();

        collection.find(
                Filters.eq(
                        "status",
                        "borrowed"
                )
        ).into(list);

        return list;
    }

    public List<Document> getByUser(
            String userId
    ) {

        List<Document> list =
                new ArrayList<>();

        collection.find(
                Filters.eq(
                        "userId",
                        new ObjectId(userId)
                )
        ).into(list);

        return list;
    }

    public List<Document> getActiveByUser(
            String userId
    ) {

        List<Document> list =
                new ArrayList<>();

        collection.find(
                Filters.and(
                        Filters.eq(
                                "userId",
                                new ObjectId(userId)
                        ),
                        Filters.eq(
                                "status",
                                "borrowed"
                        )
                )
        ).into(list);

        return list;
    }

    public String borrow(
            String userId,
            String bookId
    ) {

        ObjectId userObjectId =
                new ObjectId(userId);

        ObjectId bookObjectId =
                new ObjectId(bookId);

        Document user =
                accountCollection.find(
                        Filters.eq(
                                "_id",
                                userObjectId
                        )
                ).first();

        if (user == null) {
            return "USER_NOT_FOUND";
        }

        Document book =
                bookCollection.find(
                        Filters.eq(
                                "_id",
                                bookObjectId
                        )
                ).first();

        if (book == null) {
            return "BOOK_NOT_FOUND";
        }

        List<Document> activeBorrowings =
                getActiveByUser(userId);

        if (activeBorrowings.size()
                >= MAX_BOOKS_PER_USER) {

            return "LIMIT_REACHED";
        }

        boolean alreadyBorrowed =
                activeBorrowings.stream()
                        .anyMatch(
                                borrowing ->
                                        borrowing
                                                .getObjectId(
                                                        "bookId"
                                                )
                                                .toHexString()
                                                .equals(bookId)
                        );

        if (alreadyBorrowed) {
            return "ALREADY_BORROWED";
        }

        boolean available =
                bookService.decrementAvailable(
                        bookId
                );

        if (!available) {
            return "UNAVAILABLE";
        }

        Date borrowedAt =
                new Date();

        Document borrowing =
                new Document(
                        "userId",
                        userObjectId
                )
                .append(
                        "userName",
                        user.getString("name")
                )
                .append(
                        "userClassification",
                        user.getString(
                                "classification"
                        )
                )
                .append(
                        "bookId",
                        bookObjectId
                )
                .append(
                        "bookTitle",
                        book.getString("title")
                )
                .append(
                        "bookAuthor",
                        book.getString("author")
                )
                .append(
                        "borrowedAt",
                        borrowedAt
                )
                .append(
                        "status",
                        "borrowed"
                )
                .append(
                        "returnedAt",
                        null
                )
                .append(
                        "returnedById",
                        null
                )
                .append(
                        "returnedByName",
                        null
                );

        // Existing MongoDB behavior
        collection.insertOne(borrowing);

        // Neo4j implementation
        neo4jService.createBorrowing(
                borrowing
                        .getObjectId("_id")
                        .toHexString(),

                userId,

                bookId,

                borrowedAt
                        .toInstant()
                        .toString()
        );

        return "OK";
    }

    public boolean markAsReturned(
            String borrowingId,
            String adminId
    ) {

        Document borrowing =
                collection.find(
                        Filters.eq(
                                "_id",
                                new ObjectId(
                                        borrowingId
                                )
                        )
                ).first();

        if (borrowing == null) {
            return false;
        }

        String status =
                borrowing.getString("status");

        if ("returned".equals(status)) {
            return false;
        }

        Document admin =
                accountCollection.find(
                        Filters.eq(
                                "_id",
                                new ObjectId(adminId)
                        )
                ).first();

        if (admin == null
                || !"admin".equals(
                        admin.getString("role")
                )) {

            return false;
        }

        ObjectId bookId =
                borrowing.getObjectId("bookId");

        Date returnedAt =
                new Date();

        collection.updateOne(
                Filters.eq(
                        "_id",
                        borrowing.getObjectId("_id")
                ),
                Updates.combine(
                        Updates.set(
                                "status",
                                "returned"
                        ),
                        Updates.set(
                                "returnedAt",
                                returnedAt
                        ),
                        Updates.set(
                                "returnedById",
                                new ObjectId(adminId)
                        ),
                        Updates.set(
                                "returnedByName",
                                admin.getString(
                                        "name"
                                )
                        )
                )
        );

        bookService.incrementAvailable(
                bookId.toHexString()
        );

        // Neo4j implementation
        neo4jService.markAsReturned(
                borrowingId,
                returnedAt
                        .toInstant()
                        .toString(),
                adminId,
                admin.getString("name")
        );

        return true;
    }

    public boolean deleteHistory(
            String borrowingId,
            String adminId
    ) {

        Document borrowing =
                collection.find(
                        Filters.eq(
                                "_id",
                                new ObjectId(
                                        borrowingId
                                )
                        )
                ).first();

        if (borrowing == null) {
            return false;
        }

        Document admin =
                accountCollection.find(
                        Filters.eq(
                                "_id",
                                new ObjectId(adminId)
                        )
                ).first();

        if (admin == null
                || !"admin".equals(
                        admin.getString("role")
                )) {

            return false;
        }

        if ("borrowed".equals(
                borrowing.getString("status")
        )) {

            ObjectId bookId =
                    borrowing.getObjectId(
                            "bookId"
                    );

            if (bookId != null) {

                bookService.incrementAvailable(
                        bookId.toHexString()
                );
            }
        }

        boolean deleted =
                collection.deleteOne(
                        Filters.eq(
                                "_id",
                                new ObjectId(
                                        borrowingId
                                )
                        )
                ).getDeletedCount() > 0;

        if (deleted) {

            neo4jService.deleteBorrowing(
                    borrowingId
            );
        }

        return deleted;
    }
}