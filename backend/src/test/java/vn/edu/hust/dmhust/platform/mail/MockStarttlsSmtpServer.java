package vn.edu.hust.dmhust.platform.mail;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.IntPredicate;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManagerFactory;

/**
 * Local loopback ESMTP server with real STARTTLS and AUTH PLAIN for tests and benchmarks. Uses an
 * ephemeral self-signed certificate generated via {@code keytool} in a temp directory that is
 * removed on {@link #close()}.
 */
public final class MockStarttlsSmtpServer implements AutoCloseable {

  private final Path tempDir;
  private final ServerSocket server;
  private final SSLContext sslContext;
  private final ExecutorService workers;
  private final AtomicBoolean running = new AtomicBoolean(true);

  private final AtomicInteger connections = new AtomicInteger();
  private final AtomicInteger starttlsHandshakes = new AtomicInteger();
  private final AtomicInteger authCommands = new AtomicInteger();
  private final AtomicInteger messagesAccepted = new AtomicInteger();
  private final AtomicInteger mailFromCommands = new AtomicInteger();
  private final AtomicInteger rsetCommands = new AtomicInteger();
  private final AtomicInteger dataAttempt = new AtomicInteger();
  private final List<String> recipients = new CopyOnWriteArrayList<>();

  private final AtomicLong connectDelayMs = new AtomicLong();
  private final AtomicLong dataDelayMs = new AtomicLong();
  private final AtomicBoolean offerStarttls = new AtomicBoolean(true);
  private final AtomicBoolean failOnQuit = new AtomicBoolean(false);
  private final Set<Integer> dropOnMailFromAttempts =
      java.util.concurrent.ConcurrentHashMap.newKeySet();
  private final Set<Integer> rejectRcptAttempts =
      java.util.concurrent.ConcurrentHashMap.newKeySet();
  private final Set<Integer> tempFailDataAttempts =
      java.util.concurrent.ConcurrentHashMap.newKeySet();
  private final AtomicLong hangOnDataMs = new AtomicLong();
  private volatile IntPredicate hangPredicate = ignored -> false;
  private volatile IntPredicate dropAfterAcceptPredicate = ignored -> false;
  private volatile int quitFailCount;

  private MockStarttlsSmtpServer() throws Exception {
    this.tempDir = Files.createTempDirectory("dms-mock-smtp-");
    Path keystore = tempDir.resolve("smtp-test.p12");
    char[] pass = "changeit".toCharArray();
    Process keytool =
        new ProcessBuilder(
                Path.of(System.getProperty("java.home"), "bin", "keytool").toString(),
                "-genkeypair",
                "-alias",
                "localhost",
                "-keyalg",
                "EC",
                "-groupname",
                "secp256r1",
                "-validity",
                "2",
                "-storetype",
                "PKCS12",
                "-keystore",
                keystore.toString(),
                "-storepass",
                new String(pass),
                "-dname",
                "CN=127.0.0.1",
                "-ext",
                "SAN=IP:127.0.0.1,DNS:localhost")
            .redirectErrorStream(true)
            .start();
    String keytoolOut = new String(keytool.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
    if (!keytool.waitFor(30, TimeUnit.SECONDS) || keytool.exitValue() != 0) {
      throw new IllegalStateException("keytool failed: " + keytoolOut);
    }
    KeyStore ks = KeyStore.getInstance("PKCS12");
    try (InputStream in = Files.newInputStream(keystore)) {
      ks.load(in, pass);
    }
    KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
    kmf.init(ks, pass);
    TrustManagerFactory tmf =
        TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
    tmf.init(ks);
    this.sslContext = SSLContext.getInstance("TLS");
    this.sslContext.init(kmf.getKeyManagers(), tmf.getTrustManagers(), null);

    this.server = new ServerSocket(0, 64, InetAddress.getLoopbackAddress());
    this.workers = Executors.newVirtualThreadPerTaskExecutor();
    this.workers.submit(this::acceptLoop);
  }

  public static MockStarttlsSmtpServer start() throws Exception {
    return new MockStarttlsSmtpServer();
  }

  public String host() {
    return "127.0.0.1";
  }

  public int port() {
    return server.getLocalPort();
  }

  public SSLSocketFactory clientSocketFactory() {
    return sslContext.getSocketFactory();
  }

  /** Creates an {@link SmtpMailPort} configured against this server with STARTTLS required. */
  public SmtpMailPort mailPort(int timeoutMs) {
    org.springframework.mail.javamail.JavaMailSenderImpl sender =
        new org.springframework.mail.javamail.JavaMailSenderImpl();
    sender.setHost(host());
    sender.setPort(port());
    sender.setUsername("sender@example.test");
    sender.setPassword("secret");
    sender.setDefaultEncoding(StandardCharsets.UTF_8.name());
    java.util.Properties props = sender.getJavaMailProperties();
    props.put("mail.smtp.starttls.enable", "true");
    props.put("mail.smtp.starttls.required", "true");
    props.put("mail.smtp.ssl.checkserveridentity", "true");
    props.put("mail.smtp.ssl.socketFactory", clientSocketFactory());
    props.put("mail.smtp.ssl.socketFactory.fallback", "false");
    props.put("mail.smtp.auth", "true");
    props.put("mail.smtp.connectiontimeout", String.valueOf(timeoutMs));
    props.put("mail.smtp.timeout", String.valueOf(timeoutMs));
    props.put("mail.smtp.writetimeout", String.valueOf(timeoutMs));
    return new SmtpMailPort(sender, "DMS <sender@example.test>");
  }

  public int connections() {
    return connections.get();
  }

  public int starttlsHandshakes() {
    return starttlsHandshakes.get();
  }

  public int authCommands() {
    return authCommands.get();
  }

  public int messagesAccepted() {
    return messagesAccepted.get();
  }

  public int mailFromCommands() {
    return mailFromCommands.get();
  }

  public int rsetCommands() {
    return rsetCommands.get();
  }

  public List<String> recipients() {
    return List.copyOf(recipients);
  }

  public void connectDelayMs(long ms) {
    connectDelayMs.set(ms);
  }

  public void dataDelayMs(long ms) {
    dataDelayMs.set(ms);
  }

  public void offerStarttls(boolean offer) {
    offerStarttls.set(offer);
  }

  public void failOnQuit(boolean fail) {
    failOnQuit.set(fail);
  }

  public void dropOnMailFromAttempt(int oneBasedAttempt) {
    dropOnMailFromAttempts.add(oneBasedAttempt);
  }

  public void dropAfterAccept(IntPredicate oneBasedAcceptedIndex) {
    dropAfterAcceptPredicate = oneBasedAcceptedIndex;
  }

  public void rejectRcptAttempt(int oneBasedAttempt) {
    rejectRcptAttempts.add(oneBasedAttempt);
  }

  public void tempFailDataAttempt(int oneBasedAttempt) {
    tempFailDataAttempts.add(oneBasedAttempt);
  }

  public void hangOnData(long sleepMs, IntPredicate oneBasedAttempt) {
    hangOnDataMs.set(sleepMs);
    hangPredicate = oneBasedAttempt;
  }

  public int quitFailCount() {
    return quitFailCount;
  }

  private void acceptLoop() {
    while (running.get()) {
      Socket client;
      try {
        client = server.accept();
      } catch (IOException closed) {
        return;
      }
      connections.incrementAndGet();
      workers.submit(() -> handle(client));
    }
  }

  private void handle(Socket raw) {
    Socket socket = raw;
    try {
      socket.setSoTimeout(15_000);
      sleepQuietly(connectDelayMs.get());
      BufferedInputStream in = new BufferedInputStream(socket.getInputStream());
      OutputStream out = socket.getOutputStream();
      writeLine(out, "220 mock.local ESMTP");
      boolean tls = false;
      int currentAttempt = 0;
      String currentRcpt = null;
      while (running.get()) {
        String line = readLine(in);
        if (line == null) {
          return;
        }
        String upper = line.toUpperCase(Locale.ROOT);
        if (upper.startsWith("EHLO") || upper.startsWith("HELO")) {
          if (!tls && offerStarttls.get()) {
            writeLine(out, "250-mock.local");
            writeLine(out, "250 STARTTLS");
          } else {
            writeLine(out, "250-mock.local");
            writeLine(out, "250-AUTH PLAIN LOGIN");
            writeLine(out, "250 OK");
          }
        } else if (upper.equals("STARTTLS")) {
          writeLine(out, "220 2.0.0 Ready to start TLS");
          SSLSocket upgraded =
              (SSLSocket)
                  sslContext
                      .getSocketFactory()
                      .createSocket(
                          socket, socket.getInetAddress().getHostAddress(), socket.getPort(), true);
          upgraded.setUseClientMode(false);
          upgraded.setSoTimeout(15_000);
          upgraded.startHandshake();
          socket = upgraded;
          tls = true;
          starttlsHandshakes.incrementAndGet();
          in = new BufferedInputStream(socket.getInputStream());
          out = socket.getOutputStream();
        } else if (upper.startsWith("AUTH PLAIN")) {
          authCommands.incrementAndGet();
          writeLine(out, "235 2.7.0 Authentication successful");
        } else if (upper.startsWith("AUTH LOGIN")) {
          authCommands.incrementAndGet();
          writeLine(out, "334 VXNlcm5hbWU6");
          readLine(in);
          writeLine(out, "334 UGFzc3dvcmQ6");
          readLine(in);
          writeLine(out, "235 2.7.0 Authentication successful");
        } else if (upper.startsWith("MAIL FROM:")) {
          currentAttempt = mailFromCommands.incrementAndGet();
          currentRcpt = null;
          if (dropOnMailFromAttempts.remove(currentAttempt)) {
            socket.close();
            return;
          }
          writeLine(out, "250 2.1.0 OK");
        } else if (upper.startsWith("RCPT TO:")) {
          if (rejectRcptAttempts.contains(currentAttempt)) {
            writeLine(out, "550 5.1.1 Recipient address rejected");
          } else {
            currentRcpt = line.substring(line.indexOf(':') + 1).strip();
            writeLine(out, "250 2.1.5 OK");
          }
        } else if (upper.equals("DATA")) {
          int attempt = dataAttempt.incrementAndGet();
          writeLine(out, "354 End data with <CR><LF>.<CR><LF>");
          readData(in);
          if (hangPredicate.test(attempt)) {
            sleepQuietly(hangOnDataMs.get());
            return;
          }
          sleepQuietly(dataDelayMs.get());
          if (tempFailDataAttempts.contains(attempt)) {
            writeLine(out, "451 4.3.0 Temporary failure");
          } else {
            int accepted = messagesAccepted.incrementAndGet();
            if (currentRcpt != null) {
              recipients.add(currentRcpt);
            }
            writeLine(out, "250 2.0.0 OK accepted " + accepted);
            if (dropAfterAcceptPredicate.test(accepted)) {
              socket.close();
              return;
            }
          }
        } else if (upper.equals("RSET")) {
          rsetCommands.incrementAndGet();
          writeLine(out, "250 2.0.0 OK");
        } else if (upper.equals("NOOP")) {
          writeLine(out, "250 2.0.0 OK");
        } else if (upper.equals("QUIT")) {
          if (failOnQuit.get()) {
            quitFailCount++;
            socket.close();
            return;
          }
          writeLine(out, "221 2.0.0 Bye");
          return;
        } else {
          writeLine(out, "250 OK");
        }
      }
    } catch (IOException ignored) {
      // Client disconnected or test dropped the socket.
    } finally {
      try {
        socket.close();
      } catch (IOException ignored) {
        // Ignore close error.
      }
    }
  }

  private static String readLine(InputStream in) throws IOException {
    ByteArrayOutputStream buf = new ByteArrayOutputStream(64);
    int b;
    while ((b = in.read()) != -1) {
      if (b == '\n') {
        break;
      }
      if (b != '\r') {
        buf.write(b);
      }
    }
    if (b == -1 && buf.size() == 0) {
      return null;
    }
    return buf.toString(StandardCharsets.UTF_8);
  }

  private static void readData(InputStream in) throws IOException {
    while (true) {
      String line = readLine(in);
      if (line == null || ".".equals(line)) {
        return;
      }
    }
  }

  private static void writeLine(OutputStream out, String line) throws IOException {
    out.write((line + "\r\n").getBytes(StandardCharsets.US_ASCII));
    out.flush();
  }

  private static void sleepQuietly(long ms) {
    if (ms <= 0) {
      return;
    }
    try {
      Thread.sleep(ms);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  @Override
  public void close() throws IOException {
    running.set(false);
    try {
      server.close();
    } finally {
      workers.shutdownNow();
      try {
        workers.awaitTermination(5, TimeUnit.SECONDS);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
      deleteDir(tempDir);
    }
  }

  private static void deleteDir(Path dir) {
    try (var stream = Files.walk(dir)) {
      stream
          .sorted(java.util.Comparator.reverseOrder())
          .forEach(path -> {
            try {
              Files.deleteIfExists(path);
            } catch (IOException ignored) {
              // Best effort cleanup.
            }
          });
    } catch (IOException ignored) {
      // Best effort cleanup.
    }
  }
}
