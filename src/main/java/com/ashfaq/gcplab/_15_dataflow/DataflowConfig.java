package com.ashfaq.gcplab._15_dataflow;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.auth.oauth2.ImpersonatedCredentials;
import org.apache.beam.sdk.io.jdbc.JdbcIO;

import java.util.List;

/**
 * Names and credentials shared by the Dataflow demo classes.
 *
 * Update PROJECT_ID when you move to a new project. STAGING_BUCKET must
 * exist before the pipeline runs - Dataflow stages the pipeline's code and
 * dependencies there before launching any worker (see _03_storage for how
 * to create a bucket). INSTANCE_CONNECTION_NAME/DATABASE/DB_USER duplicate
 * _04_cloudsql.CloudSqlConnection's constants on purpose - that class is
 * package-private, so it can't be imported from here.
 */
final class DataflowConfig {

    static final String PROJECT_ID = "project-3d2fd1eb-6dd8-40b6-958";
    static final String SERVICE_ACCOUNT_EMAIL =
            "backend-dev-sa@" + PROJECT_ID + ".iam.gserviceaccount.com";

    static final String REGION = "us-central1";
    static final String STAGING_BUCKET = "gs://" + PROJECT_ID + "-dataflow-staging";
    static final String JOB_NAME = "order-totals-pipeline";

    static final String KAFKA_TOPIC = "orders-raw";

    private static final String INSTANCE_CONNECTION_NAME =
            PROJECT_ID + ":us-central1:free-trial-first-project";
    private static final String DATABASE = "postgres";
    private static final String DB_USER = "postgres";

    private DataflowConfig() {
    }

    /** Impersonates the lab service account, same pattern as every other module. */
    static GoogleCredentials newCredentials() throws Exception {
        return ImpersonatedCredentials.create(
                GoogleCredentials.getApplicationDefault(),
                SERVICE_ACCOUNT_EMAIL,
                null,
                List.of("https://www.googleapis.com/auth/cloud-platform"),
                3600);
    }

    static String kafkaBootstrapServers() {
        String value = System.getenv("KAFKA_BOOTSTRAP_SERVERS");
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "KAFKA_BOOTSTRAP_SERVERS environment variable is not set - required to connect.");
        }
        return value;
    }

    /** Same Cloud SQL Connector pattern as _04_cloudsql.CloudSqlConnection, passed as URL params instead of Properties because JdbcIO only takes a URL. */
    static JdbcIO.DataSourceConfiguration jdbcDataSourceConfiguration() {
        String password = System.getenv("DB_PASSWORD");
        if (password == null || password.isBlank()) {
            throw new IllegalStateException(
                    "DB_PASSWORD environment variable is not set - required to connect.");
        }
        String url = "jdbc:postgresql:///" + DATABASE
                + "?cloudSqlInstance=" + INSTANCE_CONNECTION_NAME
                + "&socketFactory=com.google.cloud.sql.postgres.SocketFactory";
        return JdbcIO.DataSourceConfiguration.create("org.postgresql.Driver", url)
                .withUsername(DB_USER)
                .withPassword(password);
    }
}
