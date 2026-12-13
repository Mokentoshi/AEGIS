package dev.aegis;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.File;
import org.springframework.kafka.test.EmbeddedKafkaKraftBroker;

public class LocalInfra {
  public static void main(String[] args) throws Exception {
    var pg =
        EmbeddedPostgres.builder()
            .setPort(55432)
            .setDataDirectory(new File(".local/pg"))
            .setCleanDataDirectory(false)
            .setServerConfig("listen_addresses", "127.0.0.1")
            .setServerConfig("max_connections", "100")
            .start();
    var kafka = new EmbeddedKafkaKraftBroker(1, 3, "aegis.v1", "aegis.v1.DLT").kafkaPorts(59092);
    kafka.afterPropertiesSet();
    System.out.println("INFRA_READY " + pg.getPort() + " " + kafka.getBrokersAsString());
    Runtime.getRuntime().addShutdownHook(new Thread(kafka::destroy));
    Thread.currentThread().join();
  }
}
