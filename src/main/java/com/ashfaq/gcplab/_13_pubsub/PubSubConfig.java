package com.ashfaq.gcplab._13_pubsub;

import com.google.api.gax.core.CredentialsProvider;
import com.google.api.gax.core.FixedCredentialsProvider;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.auth.oauth2.ImpersonatedCredentials;
import com.google.pubsub.v1.SubscriptionName;
import com.google.pubsub.v1.TopicName;

import java.util.List;

/**
 * Names and credentials shared by the order-events demo classes, so the
 * producer and both consumers always agree on the same topic and subscriptions.
 *
 * Update PROJECT_ID when you move to a new project.
 */
final class PubSubConfig {

    static final String PROJECT_ID = "project-3d2fd1eb-6dd8-40b6-958";
    static final String SERVICE_ACCOUNT_EMAIL =
            "backend-dev-sa@" + PROJECT_ID + ".iam.gserviceaccount.com";

    static final TopicName ORDER_TOPIC = TopicName.of(PROJECT_ID, "order-events");
    static final SubscriptionName BILLING_SUB = SubscriptionName.of(PROJECT_ID, "order-events-billing-sub");
    static final SubscriptionName ANALYTICS_SUB = SubscriptionName.of(PROJECT_ID, "order-events-analytics-sub");

    static final int ACK_DEADLINE_SECONDS = 30;

    private PubSubConfig() {
    }

    /** Impersonates the lab service account, same pattern as every other module. */
    static CredentialsProvider newCredentials() throws Exception {
        ImpersonatedCredentials impersonated = ImpersonatedCredentials.create(
                GoogleCredentials.getApplicationDefault(),
                SERVICE_ACCOUNT_EMAIL,
                null,
                List.of("https://www.googleapis.com/auth/cloud-platform"),
                3600);
        return FixedCredentialsProvider.create(impersonated);
    }
}
