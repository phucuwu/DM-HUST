package vn.edu.hust.dmhust.modules.finance.application.evidence;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.*;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceRequest;
import vn.edu.hust.dmhust.modules.finance.domain.Sha256;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;

class EvidenceHandlersTest {
  private final UUID actor = UUID.randomUUID(), request = UUID.randomUUID();
  private final Instant at = Instant.parse("2026-12-01T00:00:00Z");
  private final PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
  private final RequestWriteRepository requests = mock(RequestWriteRepository.class);
  private final EvidenceWriteRepository writes = mock(EvidenceWriteRepository.class);

  private ManageEvidenceHandler manage() {
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    return new ManageEvidenceHandler(
        manager, Clock.fixed(at, ZoneOffset.UTC), requests, writes, JsonMapper.builder().build());
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void lostResponseReplaysOriginalMetadataAndStoresPrivateBytesOnlyOnce() {
    TransactionSynchronizationManager.setActualTransactionActive(true);
    var response = new AtomicReference<String>();
    when(requests.claim(any())).thenAnswer(i -> Optional.ofNullable(response.get()));
    doAnswer(
            i -> {
              response.set(i.getArgument(1));
              return null;
            })
        .when(requests)
        .complete(any(), anyString());
    var handler = manage();
    byte[] bytes = "Private UTF8 evidence".getBytes(StandardCharsets.UTF_8);
    var first =
        handler.store(
            actor,
            request,
            FinanceEvidence.Kind.CORRECTION,
            "text/plain",
            new ByteArrayInputStream(bytes));
    var later =
        new ManageEvidenceHandler(
            manager,
            Clock.fixed(at.plusSeconds(60), ZoneOffset.UTC),
            requests,
            writes,
            JsonMapper.builder().build());
    assertThat(
            later.store(
                actor,
                request,
                FinanceEvidence.Kind.CORRECTION,
                "text/plain",
                new ByteArrayInputStream(bytes)))
        .isEqualTo(first);
    var saved = ArgumentCaptor.forClass(FinanceEvidence.class);
    verify(writes).store(saved.capture());
    assertThat(saved.getValue().content()).containsExactly(bytes);
    assertThat(first.createdAt()).isEqualTo(at);
    verify(requests, times(1)).complete(any(), anyString());
    var keys = ArgumentCaptor.forClass(FinanceRequest.class);
    verify(requests, times(2)).claim(keys.capture());
    assertThat(keys.getAllValues())
        .extracting(FinanceRequest::payloadSha256)
        .containsOnly(keys.getValue().payloadSha256());
    assertThat(response.get()).doesNotContain("Private UTF8 evidence");
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void invalidSourceAndReadFailureDoNotClaimRequestAndStreamReadIsBounded() {
    TransactionSynchronizationManager.setActualTransactionActive(true);
    var handler = manage();
    var oversized = new ByteArrayInputStream(new byte[5242882]);
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            handler.store(
                actor, request, FinanceEvidence.Kind.CORRECTION, "text/plain", oversized));
    assertThat(oversized.available()).isOne();
    for (byte[] bytes : List.of(new byte[0], new byte[] {(byte) 255}))
      assertThatIllegalArgumentException()
          .isThrownBy(() ->
              handler.store(
                  actor,
                  request,
                  FinanceEvidence.Kind.CORRECTION,
                  "text/plain",
                  new ByteArrayInputStream(bytes)));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            handler.store(
                actor,
                request,
                FinanceEvidence.Kind.CORRECTION,
                "image/png",
                new ByteArrayInputStream(new byte[] {65})));
    var broken =
        new InputStream() {
          @Override
          public int read() throws IOException {
            throw new IOException("Synthetic input failure");
          }
        };
    assertThatThrownBy(() ->
            handler.store(actor, request, FinanceEvidence.Kind.CORRECTION, "text/plain", broken))
        .isInstanceOf(UncheckedIOException.class);
    verifyNoInteractions(requests, writes);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void malformedOrMismatchedReplayCannotBecomeSuccessfulEvidenceUpload() {
    TransactionSynchronizationManager.setActualTransactionActive(true);
    var handler = manage();
    when(requests.claim(any())).thenReturn(Optional.of("{}"));
    assertThatThrownBy(() ->
            handler.store(
                actor,
                request,
                FinanceEvidence.Kind.CORRECTION,
                "text/plain",
                new ByteArrayInputStream(new byte[] {65})))
        .isInstanceOf(tools.jackson.core.JacksonException.class);
    when(requests.claim(any())).thenReturn(Optional.of("{\"id\":null,\"id\":null}"));
    assertThatThrownBy(() ->
            handler.store(
                actor,
                request,
                FinanceEvidence.Kind.CORRECTION,
                "text/plain",
                new ByteArrayInputStream(new byte[] {65})))
        .isInstanceOf(tools.jackson.core.JacksonException.class);
    verifyNoInteractions(writes);
    verify(requests, never()).complete(any(), anyString());
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void privateContentUsesVerifiedImmutableFactsAndDistinguishesAbsenceFromLostBytes() {
    var reads = mock(EvidenceReadRepository.class);
    UUID id = UUID.randomUUID(), absent = UUID.randomUUID();
    var value =
        FinanceEvidence.create(
            id, FinanceEvidence.Kind.CORRECTION, "text/plain", new byte[] {65}, actor, at);
    var row =
        new EvidenceRow(
            id,
            value.kind(),
            value.sha256(),
            value.sizeBytes(),
            value.mediaType(),
            actor,
            at,
            false);
    when(reads.find(id)).thenReturn(Optional.of(row));
    when(reads.find(absent)).thenReturn(Optional.empty());
    when(reads.content(id)).thenReturn(Optional.of(value.content()));
    var handler = new ReadEvidenceHandler(reads);
    var loaded = handler.content(id).orElseThrow();
    loaded.content()[0] = 0;
    assertThat(handler.content(id).orElseThrow().content()).containsExactly((byte) 65);
    assertThat(handler.content(absent)).isEmpty();
    verify(reads, never()).content(absent);
    when(reads.content(id)).thenReturn(Optional.empty());
    assertThatIllegalStateException().isThrownBy(() -> handler.content(id));
  }

  @AfterEach
  void clear() {
    TransactionSynchronizationManager.clear();
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void uploadCannotEscapeCallerWriteTransaction() {
    var handler = manage();
    assertThatIllegalStateException()
        .isThrownBy(() ->
            handler.store(
                actor,
                request,
                FinanceEvidence.Kind.CORRECTION,
                "text/plain",
                new ByteArrayInputStream(new byte[] {65})));
    TransactionSynchronizationManager.setActualTransactionActive(true);
    TransactionSynchronizationManager.setCurrentTransactionReadOnly(true);
    assertThatIllegalStateException()
        .isThrownBy(() ->
            handler.store(
                actor,
                request,
                FinanceEvidence.Kind.CORRECTION,
                "text/plain",
                new ByteArrayInputStream(new byte[] {65})));
    verifyNoInteractions(requests, writes);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  void readRejectsStoredDigestMismatchRatherThanReturningUnverifiedBytes() {
    var reads = mock(EvidenceReadRepository.class);
    UUID id = UUID.randomUUID();
    when(reads.find(id))
        .thenReturn(
            Optional.of(
                new EvidenceRow(
                    id,
                    FinanceEvidence.Kind.CORRECTION,
                    "0".repeat(64),
                    1,
                    "text/plain",
                    actor,
                    at,
                    false)));
    when(reads.content(id)).thenReturn(Optional.of(new byte[] {65}));
    assertThatIllegalStateException().isThrownBy(() -> new ReadEvidenceHandler(reads).content(id));
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void metadataUsesIntegrityQueryWithoutLoadingBlobAndRejectsCorruption() {
    UUID id = UUID.randomUUID();
    var value =
        FinanceEvidence.create(
            id, FinanceEvidence.Kind.CORRECTION, "text/plain", new byte[] {65}, actor, at);
    var row =
        new EvidenceRow(
            id,
            value.kind(),
            value.sha256(),
            value.sizeBytes(),
            value.mediaType(),
            actor,
            at,
            false);
    var reads =
        new EvidenceReadRepository() {
          @Override
          public Optional<EvidenceRow> find(UUID target) {
            throw new AssertionError("metadata() must use findWithIntegrity()");
          }

          @Override
          public Optional<byte[]> content(UUID target) {
            throw new AssertionError("metadata() must not materialize content bytes");
          }

          @Override
          public Optional<EvidenceIntegrity> findWithIntegrity(UUID target) {
            return Optional.of(new EvidenceIntegrity(row, true, value.sizeBytes(), value.sha256()));
          }
        };
    var handler = new ReadEvidenceHandler(reads);
    assertThat(handler.metadata(id)).contains(row);

    var missingBytes = mock(EvidenceReadRepository.class);
    when(missingBytes.findWithIntegrity(id))
        .thenReturn(Optional.of(new EvidenceReadRepository.EvidenceIntegrity(row, false, 0, null)));
    assertThatIllegalStateException()
        .isThrownBy(() -> new ReadEvidenceHandler(missingBytes).metadata(id));

    var wrongDigest = mock(EvidenceReadRepository.class);
    when(wrongDigest.findWithIntegrity(id))
        .thenReturn(
            Optional.of(
                new EvidenceReadRepository.EvidenceIntegrity(
                    row, true, value.sizeBytes(), "0".repeat(64))));
    assertThatIllegalStateException()
        .isThrownBy(() -> new ReadEvidenceHandler(wrongDigest).metadata(id));

    var wrongSize = mock(EvidenceReadRepository.class);
    when(wrongSize.findWithIntegrity(id))
        .thenReturn(
            Optional.of(
                new EvidenceReadRepository.EvidenceIntegrity(
                    row, true, value.sizeBytes() + 1, value.sha256())));
    assertThatIllegalStateException()
        .isThrownBy(() -> new ReadEvidenceHandler(wrongSize).metadata(id));

    var invalidMedia =
        new EvidenceRow(
            id, value.kind(), value.sha256(), value.sizeBytes(), "text/html", actor, at, false);
    var badMediaRepo = mock(EvidenceReadRepository.class);
    when(badMediaRepo.findWithIntegrity(id))
        .thenReturn(
            Optional.of(
                new EvidenceReadRepository.EvidenceIntegrity(
                    invalidMedia, true, value.sizeBytes(), value.sha256())));
    assertThatIllegalStateException()
        .isThrownBy(() -> new ReadEvidenceHandler(badMediaRepo).metadata(id));
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void metadataRejectsStoredBytesThatAreNotUtf8EvenWhenSizeAndDigestMatch() {
    UUID id = UUID.randomUUID();
    byte[] malformed = {(byte) 0xC3, 0x28};
    var row =
        new EvidenceRow(
            id,
            FinanceEvidence.Kind.CORRECTION,
            Sha256.hex(malformed),
            malformed.length,
            "text/plain",
            actor,
            at,
            false);
    var reads = mock(EvidenceReadRepository.class, CALLS_REAL_METHODS);
    doReturn(Optional.of(row)).when(reads).find(id);
    doReturn(Optional.of(malformed)).when(reads).content(id);

    var handler = new ReadEvidenceHandler(reads);
    assertThatIllegalStateException().isThrownBy(() -> handler.metadata(id));
    assertThatIllegalStateException().isThrownBy(() -> handler.content(id));
  }
}
