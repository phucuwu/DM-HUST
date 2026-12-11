package vn.edu.hust.dmhust.modules.application.application.port.read;

import java.util.List;

/** One page of rows and the total count. */
public record ReadSlice<T>(List<T> items, long total) {
  public ReadSlice {
    items = List.copyOf(items);
  }
}
