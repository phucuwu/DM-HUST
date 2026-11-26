package vn.edu.hust.dmhust.modules.housing.application.port.read;

import java.util.List;

public record ReadSlice<T>(List<T> items, long total) {
  public ReadSlice {
    items = List.copyOf(items);
  }
}
