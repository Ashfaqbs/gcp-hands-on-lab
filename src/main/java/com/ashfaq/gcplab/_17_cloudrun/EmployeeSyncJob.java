package com.ashfaq.gcplab._17_cloudrun;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.ReplaceOptions;
import org.bson.Document;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Properties;

/**
 * This IS a Cloud Run Job, once containerized: reads every row from the
 * Postgres employees table (same table _04_cloudsql uses), writes each one
 * into a MongoDB collection, then exits. No HTTP server, no "stay alive"
 * loop - it runs to completion and stops, which is exactly the shape
 * Cloud Run Jobs expect (unlike a Cloud Run service, which keeps running
 * to answer requests). Nothing here manages a cluster, a node, or a
 * machine type - that's GCP's problem once this is deployed as a job.
 *
 * Upserts by employeeId rather than always inserting, on purpose: Cloud
 * Run Jobs can retry a failed attempt, and a plain insert would create
 * duplicates on a retry. Idempotent writes are what make "it might run
 * twice" safe - same reason Scheduler's and Pub/Sub's at-least-once
 * delivery mattered in earlier modules.
 *
 * See Dockerfile in this module for how this gets packaged, and README.md
 * for the gcloud commands that create and run the actual Cloud Run Job
 * resource.
 *
 * INSTANCE_CONNECTION_NAME/DATABASE/DB_USER duplicate
 * _04_cloudsql.CloudSqlConnection's constants on purpose - that class is
 * package-private, so it can't be imported from here (same reason
 * _15_dataflow.DataflowConfig duplicates them too).
 *
 * Run locally with:
 *   mvn -q compile exec:java -Dexec.mainClass=com.ashfaq.gcplab._17_cloudrun.EmployeeSyncJob
 */
public final class EmployeeSyncJob {

    private static final String INSTANCE_CONNECTION_NAME =
            "project-3d2fd1eb-6dd8-40b6-958:us-central1:free-trial-first-project";
    private static final String DATABASE = "postgres";
    private static final String DB_USER = "postgres";

    private static final String MONGO_DATABASE = "gcplab";
    private static final String MONGO_COLLECTION = "employees";

    private EmployeeSyncJob() {
    }

    public static void main(String[] args) throws Exception {
        try (Connection pg = postgresConnection();
             MongoClient mongo = MongoClients.create(mongoUri())) {

            MongoCollection<Document> collection = mongo.getDatabase(MONGO_DATABASE)
                    .getCollection(MONGO_COLLECTION);

            int synced = 0;
            String sql = "SELECT id, name, role, created_at FROM employees ORDER BY id";
            try (Statement stmt = pg.createStatement();
                 ResultSet rs = stmt.executeQuery(sql)) {
                while (rs.next()) {
                    int employeeId = rs.getInt("id");
                    Document doc = new Document()
                            .append("employeeId", employeeId)
                            .append("name", rs.getString("name"))
                            .append("role", rs.getString("role"))
                            .append("createdAt", rs.getTimestamp("created_at"));
                    collection.replaceOne(
                            new Document("employeeId", employeeId),
                            doc,
                            new ReplaceOptions().upsert(true));
                    synced++;
                }
            }

            System.out.println("Synced " + synced + " employee(s) from Postgres to MongoDB.");
        }
    }

    private static Connection postgresConnection() throws Exception {
        String password = System.getenv("DB_PASSWORD");
        if (password == null || password.isBlank()) {
            throw new IllegalStateException("DB_PASSWORD environment variable is not set.");
        }
        String jdbcUrl = "jdbc:postgresql:///" + DATABASE;
        Properties props = new Properties();
        props.setProperty("user", DB_USER);
        props.setProperty("password", password);
        props.setProperty("socketFactory", "com.google.cloud.sql.postgres.SocketFactory");
        props.setProperty("cloudSqlInstance", INSTANCE_CONNECTION_NAME);
        return DriverManager.getConnection(jdbcUrl, props);
    }

    private static String mongoUri() {
        String uri = System.getenv("MONGODB_URI");
        if (uri == null || uri.isBlank()) {
            throw new IllegalStateException("MONGODB_URI environment variable is not set.");
        }
        return uri;
    }
}
