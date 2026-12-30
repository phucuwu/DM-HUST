package vn.edu.hust.dmhust.modules.finance.api;

import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.jpa.JpaSystemException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.TransactionSystemException;
import vn.edu.hust.dmhust.platform.web.ApiErrorResponse;

/**
 * The 503 of the two operations that post a receipt. Lock contention is not an outage: it stays
 * with the platform handler, which answers 409 with one code for every module.
 */
final class PostingAvailability {
  private static final Logger LOG = LoggerFactory.getLogger(PostingAvailability.class);

  private PostingAvailability() {}

  static <T> T require(Supplier<T> posting) {
    try {
      return posting.get();
    } catch (PessimisticLockingFailureException contention) {
      throw contention;
    } catch (DataAccessResourceFailureException
        | TransientDataAccessException
        | CannotCreateTransactionException
        | TransactionSystemException unavailable) {
      throw new UnavailableException(unavailable);
    } catch (JpaSystemException failure) {
      // A connection lost mid-transaction also fails the rollback, and that failure replaces the
      // original one. Other uncategorized errors are not an outage.
      if (failure.getCause() instanceof org.hibernate.TransactionException) {
        throw new UnavailableException(failure);
      }
      throw failure;
    }
  }

  static final class UnavailableException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private UnavailableException(RuntimeException cause) {
      super("Posting data is unavailable", cause);
    }

    ResponseEntity<ApiErrorResponse> response() {
      LOG.error("Posting data is unavailable", getCause());
      return ResponseEntity.status(503)
          .cacheControl(CacheControl.noStore())
          .contentType(MediaType.APPLICATION_JSON)
          .body(ApiErrorResponse.of("PAYMENT_POSTING_UNAVAILABLE", "Posting data is unavailable."));
    }
  }
}
