package vn.edu.hust.dmhust.modules.identity.api.port;

import jakarta.servlet.http.HttpServletRequest;
import java.net.InetAddress;

/**
 * The trusted source address of a request (S2-F12 research R-11): the direct peer, or the nearest
 * untrusted {@code X-Forwarded-For} hop behind {@code DMS_TRUSTED_PROXIES}, as registration does.
 */
public interface ClientAddresses {

  InetAddress of(HttpServletRequest request);
}
