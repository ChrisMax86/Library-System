// Neo4jService.java
package com.maxino.library;

import org.neo4j.driver.Driver;
import org.neo4j.driver.Session;

public class Neo4jService {

    private final Driver driver;

    public Neo4jService() {
        this.driver = Neo4jConfig.getDriver();
    }

    // =========================================================
    // USER
    // =========================================================

    public void createUser(
            String userId,
            String name,
            String classification
    ) {

        try (Session session = driver.session()) {

            session.run(
                    """
                    MERGE (u:User {id: $id})
                    SET u.name = $name,
                        u.classification = $classification
                    """,

                    org.neo4j.driver.Values.parameters(
                            "id", userId,
                            "name", name,
                            "classification", classification
                    )
            );
        }
    }

    public void updateUser(
            String userId,
            String name,
            String classification
    ) {

        try (Session session = driver.session()) {

            session.run(
                    """
                    MATCH (u:User {id: $id})
                    SET u.name = $name,
                        u.classification = $classification
                    """,

                    org.neo4j.driver.Values.parameters(
                            "id", userId,
                            "name", name,
                            "classification", classification
                    )
            );
        }
    }

    public void deleteUser(String userId) {

        try (Session session = driver.session()) {

            session.run(
                    """
                    MATCH (u:User {id: $id})
                    OPTIONAL MATCH (u)-[:BORROWED]->(br:Borrowing)
                    DETACH DELETE u, br
                    """,

                    org.neo4j.driver.Values.parameters(
                            "id", userId
                    )
            );
        }
    }

    // =========================================================
    // BOOK
    // =========================================================

    public void createBook(
            String bookId,
            String title,
            String author,
            String category,
            String isbn
    ) {

        try (Session session = driver.session()) {

            session.run(
                    """
                    MERGE (b:Book {id: $id})
                    SET b.title = $title,
                        b.author = $author,
                        b.category = $category,
                        b.isbn = $isbn
                    """,

                    org.neo4j.driver.Values.parameters(
                            "id", bookId,
                            "title", title,
                            "author", author,
                            "category", category,
                            "isbn", isbn
                    )
            );
        }
    }

    public void updateBook(
            String bookId,
            String title,
            String author,
            String category,
            String isbn
    ) {

        try (Session session = driver.session()) {

            session.run(
                    """
                    MATCH (b:Book {id: $id})
                    SET b.title = $title,
                        b.author = $author,
                        b.category = $category,
                        b.isbn = $isbn
                    """,

                    org.neo4j.driver.Values.parameters(
                            "id", bookId,
                            "title", title,
                            "author", author,
                            "category", category,
                            "isbn", isbn
                    )
            );
        }
    }

    public void deleteBook(String bookId) {

        try (Session session = driver.session()) {

            session.run(
                    """
                    MATCH (b:Book {id: $id})
                    OPTIONAL MATCH (br:Borrowing)-[:OF_BOOK]->(b)
                    DETACH DELETE b, br
                    """,

                    org.neo4j.driver.Values.parameters(
                            "id", bookId
                    )
            );
        }
    }

    // =========================================================
    // BORROWING
    // =========================================================

    public void createBorrowing(
            String borrowingId,
            String userId,
            String bookId,
            String borrowedAt
    ) {

        try (Session session = driver.session()) {

            session.run(
                    """
                    MATCH (u:User {id: $userId})
                    MATCH (b:Book {id: $bookId})

                    MERGE (br:Borrowing {id: $borrowingId})

                    SET br.borrowedAt = $borrowedAt,
                        br.status = 'borrowed'

                    MERGE (u)-[:BORROWED]->(br)
                    MERGE (br)-[:OF_BOOK]->(b)
                    """,

                    org.neo4j.driver.Values.parameters(
                            "borrowingId", borrowingId,
                            "userId", userId,
                            "bookId", bookId,
                            "borrowedAt", borrowedAt
                    )
            );
        }
    }

    public void markAsReturned(
            String borrowingId,
            String returnedAt,
            String returnedById,
            String returnedByName
    ) {

        try (Session session = driver.session()) {

            session.run(
                    """
                    MATCH (br:Borrowing {id: $id})

                    SET br.status = 'returned',
                        br.returnedAt = $returnedAt,
                        br.returnedById = $returnedById,
                        br.returnedByName = $returnedByName

                    WITH br
                    OPTIONAL MATCH (u:User)-[r:BORROWED]->(br)
                    DELETE r
                    """,

                    org.neo4j.driver.Values.parameters(
                            "id", borrowingId,
                            "returnedAt", returnedAt,
                            "returnedById", returnedById,
                            "returnedByName", returnedByName
                    )
            );
        }
    }

    public void deleteBorrowing(String borrowingId) {

        try (Session session = driver.session()) {

            session.run(
                    """
                    MATCH (br:Borrowing {id: $id})
                    DETACH DELETE br
                    """,

                    org.neo4j.driver.Values.parameters(
                            "id", borrowingId
                    )
            );
        }
    }

    public void close() {
        Neo4jConfig.close();
    }
}