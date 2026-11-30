// Neo4jConfig.java
package com.maxino.library;

import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.Driver;
import org.neo4j.driver.GraphDatabase;

public class Neo4jConfig {

    private static final String CONNECTION_STRING =
            "bolt://localhost:7687";

    private static final String USERNAME =
            "neo4j";

    private static final String PASSWORD =
            "ryuga123";

    private static Driver driver;

    public static Driver getDriver() {

        if (driver == null) {

            driver = GraphDatabase.driver(
                    CONNECTION_STRING,
                    AuthTokens.basic(
                            USERNAME,
                            PASSWORD
                    )
            );

            driver.verifyConnectivity();
        }

        return driver;
    }

    public static void close() {

        if (driver != null) {
            driver.close();
            driver = null;
        }
    }
}