// AccountService.java
package com.maxino.library;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.mindrot.jbcrypt.BCrypt;

import java.util.ArrayList;
import java.util.List;

public class AccountService {

    private final MongoCollection<Document> collection;

    public AccountService() {
        MongoDatabase db = MongoConfig.getDatabase();
        this.collection = db.getCollection("accounts");
    }

    public List<Document> getAll() {
        List<Document> accounts = new ArrayList<>();
        collection.find().into(accounts);
        return accounts;
    }

    public Document getById(String id) {
        return collection.find(
                Filters.eq("_id", new ObjectId(id))
        ).first();
    }

    public Document getByEmail(String email) {
        return collection.find(
                Filters.eq("email", email.toLowerCase())
        ).first();
    }

    public void create(
            Document account,
            Neo4jService neo4jService
    ) {

        String email = account.getString("email");

        if (email != null) {
            account.put("email", email.toLowerCase());
        }

        String password = account.getString("password");

        if (password != null && !password.isEmpty()) {
            account.put(
                    "passwordHash",
                    BCrypt.hashpw(
                            password,
                            BCrypt.gensalt()
                    )
            );
        }

        account.remove("password");

        // Existing MongoDB behavior
        collection.insertOne(account);

        // Neo4j implementation
        neo4jService.createUser(
                account.getObjectId("_id").toHexString(),
                account.getString("name"),
                account.getString("classification")
        );
    }

    public void update(
            String id,
            Document updates,
            Neo4jService neo4jService
    ) {

        String password = updates.getString("password");

        if (password != null && !password.isEmpty()) {

            updates.put(
                    "passwordHash",
                    BCrypt.hashpw(
                            password,
                            BCrypt.gensalt()
                    )
            );

        } else {

            updates.remove("password");
            updates.remove("passwordHash");
        }

        String email = updates.getString("email");

        if (email != null) {
            updates.put(
                    "email",
                    email.toLowerCase()
            );
        }

        updates.remove("_id");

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

        // Update Neo4j User node
        neo4jService.updateUser(
                id,
                updates.getString("name"),
                updates.getString("classification")
        );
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
            neo4jService.deleteUser(id);
        }

        return deleted;
    }

    public boolean verifyPassword(
            String email,
            String password
    ) {

        Document account = getByEmail(email);

        if (account == null) {
            return false;
        }

        String hash =
                account.getString("passwordHash");

        if (hash == null) {
            return false;
        }

        return BCrypt.checkpw(
                password,
                hash
        );
    }
}