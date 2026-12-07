package com.ashfaq.gcplab._15_dataflow;

import org.apache.beam.runners.dataflow.DataflowRunner;
import org.apache.beam.runners.dataflow.options.DataflowPipelineOptions;
import org.apache.beam.sdk.Pipeline;
import org.apache.beam.sdk.io.jdbc.JdbcIO;
import org.apache.beam.sdk.io.kafka.KafkaIO;
import org.apache.beam.sdk.options.PipelineOptionsFactory;
import org.apache.beam.sdk.transforms.MapElements;
import org.apache.beam.sdk.transforms.Values;
import org.apache.beam.sdk.values.TypeDescriptor;
import org.apache.kafka.common.serialization.StringDeserializer;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * The Beam pipeline itself: Kafka in, a tax calculation, Postgres out. Runs
 * on the DataflowRunner, so submitting this (running main) is what actually
 * creates the Dataflow job - unlike Scheduler/Pub/Sub, there is no separate
 * "create job" API call. See DataflowJobControl for stopping/draining it
 * afterwards, and this module's README for why there is no "pause".
 *
 * Prerequisite: an order_totals table in the Postgres instance
 * _04_cloudsql already uses:
 *   CREATE TABLE order_totals (
 *     order_id TEXT, amount NUMERIC, tax NUMERIC, total NUMERIC,
 *     processed_at TIMESTAMPTZ DEFAULT now());
 * And a Kafka topic named by DataflowConfig.KAFKA_TOPIC, reachable at
 * KAFKA_BOOTSTRAP_SERVERS, carrying messages shaped "orderId,amount".
 *
 * Run with:
 *   mvn -q compile exec:java -Dexec.mainClass=com.ashfaq.gcplab._15_dataflow.OrderTotalsPipeline
 */
public final class OrderTotalsPipeline {

    private static final BigDecimal TAX_RATE = new BigDecimal("0.18");

    private OrderTotalsPipeline() {
    }

    public static void main(String[] args) throws Exception {
        DataflowPipelineOptions options = PipelineOptionsFactory
                .fromArgs(args)
                .withValidation()
                .as(DataflowPipelineOptions.class);

        if (options.getProject() == null) {
            options.setProject(DataflowConfig.PROJECT_ID);
        }
        if (options.getRegion() == null) {
            options.setRegion(DataflowConfig.REGION);
        }
        if (options.getGcpTempLocation() == null) {
            options.setGcpTempLocation(DataflowConfig.STAGING_BUCKET + "/temp");
        }
        options.setRunner(DataflowRunner.class);
        options.setJobName(DataflowConfig.JOB_NAME);
        options.setStreaming(true);
        options.setGcpCredential(DataflowConfig.newCredentials());

        Pipeline pipeline = Pipeline.create(options);

        pipeline
                .apply("ReadFromKafka", KafkaIO.<String, String>read()
                        .withBootstrapServers(DataflowConfig.kafkaBootstrapServers())
                        .withTopic(DataflowConfig.KAFKA_TOPIC)
                        .withKeyDeserializer(StringDeserializer.class)
                        .withValueDeserializer(StringDeserializer.class)
                        .withoutMetadata())
                .apply("ExtractValue", Values.create())
                .apply("ComputeOrderTotal", MapElements.into(TypeDescriptor.of(OrderTotal.class))
                        .via(OrderTotalsPipeline::parseAndCompute))
                .apply("WriteToPostgres", JdbcIO.<OrderTotal>write()
                        .withDataSourceConfiguration(DataflowConfig.jdbcDataSourceConfiguration())
                        .withStatement("INSERT INTO order_totals (order_id, amount, tax, total) VALUES (?, ?, ?, ?)")
                        .withPreparedStatementSetter((element, statement) -> {
                            statement.setString(1, element.orderId());
                            statement.setBigDecimal(2, element.amount());
                            statement.setBigDecimal(3, element.tax());
                            statement.setBigDecimal(4, element.total());
                        }));

        pipeline.run();
    }

    private static OrderTotal parseAndCompute(String rawMessage) {
        String[] parts = rawMessage.split(",", 2);
        if (parts.length != 2) {
            throw new IllegalArgumentException("Expected 'orderId,amount', got: " + rawMessage);
        }
        BigDecimal amount = new BigDecimal(parts[1].trim());
        BigDecimal tax = amount.multiply(TAX_RATE).setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = amount.add(tax);
        return new OrderTotal(parts[0].trim(), amount, tax, total);
    }
}
