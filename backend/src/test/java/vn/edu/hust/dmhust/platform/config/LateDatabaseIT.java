package vn.edu.hust.dmhust.platform.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import vn.edu.hust.dmhust.support.AppRunner;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * The service survives a database that comes up after it. The application connects through a local
 * port that refuses connections until the application has logged that it waits.
 */
@ExtendWith(OutputCaptureExtension.class)
class LateDatabaseIT {

  @Test
  void startupWaitsForADatabaseThatComesUpLater(CapturedOutput output) throws Exception {
    String direct = SharedPostgres.freshDatabase();
    try (ServerSocket port = new ServerSocket()) {
      port.setReuseAddress(true);
      port.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
      InetSocketAddress address = (InetSocketAddress) port.getLocalSocketAddress();
      port.close(); // Nothing listens: a connection is refused.
      Map<String, String> props =
          AppRunner.database(
              "jdbc:postgresql://127.0.0.1:"
                  + address.getPort()
                  + "/"
                  + SharedPostgres.databaseName(direct));

      CompletableFuture<ConfigurableApplicationContext> starting =
          CompletableFuture.supplyAsync(() -> AppRunner.start(props, "test"));
      while (!output.getAll().contains("Database not reachable")) {
        assertThat(starting).as("startup before the database is up").isNotDone();
        Thread.sleep(50);
      }
      try (ServerSocket database = new ServerSocket()) {
        database.setReuseAddress(true);
        database.bind(address);
        forwardInBackground(database);
        try (ConfigurableApplicationContext app = starting.get(3, TimeUnit.MINUTES)) {
          assertThat(app.getBean(HealthEndpoint.class).healthForPath("readiness").getStatus())
              .isEqualTo(Status.UP);
        }
      }
    }
  }

  private static void forwardInBackground(ServerSocket database) {
    Thread.ofVirtual()
        .start(() -> {
          try {
            while (true) {
              Socket client = database.accept();
              Socket server =
                  new Socket(
                      SharedPostgres.CONTAINER.getHost(),
                      SharedPostgres.CONTAINER.getMappedPort(5432));
              copyInBackground(client, server);
              copyInBackground(server, client);
            }
          } catch (IOException e) {
            // The test closed the port.
          }
        });
  }

  private static void copyInBackground(Socket from, Socket to) {
    Thread.ofVirtual()
        .start(() -> {
          try (from;
              to;
              InputStream in = from.getInputStream()) {
            in.transferTo(to.getOutputStream());
          } catch (IOException e) {
            // One side closed the connection; both are closed now.
          }
        });
  }
}
